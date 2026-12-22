package com.example.geofence

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import com.example.StopWakeApp
import com.example.data.StopAlarm
import com.example.ui.alarm.AlarmRingingActivity
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Foreground service with location type that tracks live distance/ETA during an armed trip,
 * updates the ongoing notification, fires optional 2x-radius pre-arrival heads-up alerts,
 * and triggers the wake-up alarm as a reliable companion to Google Play GeofencingClient.
 */
class TripTrackingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var fusedClient: FusedLocationProviderClient
    private var activeAlarms: List<StopAlarm> = emptyList()
    private var alarmsJob: Job? = null
    private var useMetricUnits: Boolean = true
    private var escalateVolume: Boolean = true

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val location = result.lastLocation ?: return
            handleLocationUpdate(location)
        }
    }

    override fun onCreate() {
        super.onCreate()
        fusedClient = LocationServices.getFusedLocationProviderClient(this)
        NotificationHelper.createChannels(this)
        startForegroundSafe()
        observeData()
        startLocationUpdates()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_SERVICE) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForegroundSafe()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        runCatching { fusedClient.removeLocationUpdates(locationCallback) }
        alarmsJob?.cancel()
        serviceScope.cancel()
        LiveTripTracker.clear()
        NotificationHelper.cancelTrackingNotification(this)
        super.onDestroy()
    }

    private fun startForegroundSafe() {
        val notification = NotificationHelper.buildTrackingNotification(
            context = this,
            alarmName = activeAlarms.firstOrNull()?.name ?: "Destination",
            distanceText = "Locating…",
            etaText = "—",
            radiusText = GeoUtils.formatRadiusShort(
                activeAlarms.firstOrNull()?.radiusMeters ?: 1000,
                useMetricUnits,
            ),
            progressPercent = 0,
            activeCount = activeAlarms.size.coerceAtLeast(1),
        )
        startForeground(NotificationHelper.NOTIFICATION_ID_TRACKING, notification)
    }

    private fun observeData() {
        val app = application as StopWakeApp
        alarmsJob = serviceScope.launch {
            launch {
                app.preferencesRepository.preferences.collect { prefs ->
                    useMetricUnits = prefs.useMetricUnits
                    escalateVolume = prefs.escalateVolume
                }
            }
            app.alarmRepository.activeAlarms.collect { alarms ->
                activeAlarms = alarms
                if (alarms.isEmpty()) {
                    stopSelf()
                } else {
                    LiveTripTracker.update {
                        it.copy(
                            isTracking = true,
                            primaryAlarmId = alarms.first().id,
                        )
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        if (!GeoUtils.hasAnyLocationPermission(this)) {
            stopSelf()
            return
        }
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 8_000L)
            .setMinUpdateIntervalMillis(4_000L)
            .setMinUpdateDistanceMeters(15f)
            .build()
        runCatching {
            fusedClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
            fusedClient.lastLocation.addOnSuccessListener { loc ->
                if (loc != null) handleLocationUpdate(loc)
            }
        }
    }

    private fun handleLocationUpdate(location: Location) {
        val alarms = activeAlarms
        if (alarms.isEmpty()) {
            stopSelf()
            return
        }

        val app = application as StopWakeApp
        val updatedDistances = mutableMapOf<Long, Double>()
        val speedMps = if (location.hasSpeed()) location.speed else null

        var closestAlarm: StopAlarm? = null
        var closestDist = Double.MAX_VALUE

        alarms.forEach { alarm ->
            val distance = GeoUtils.haversineMeters(
                location.latitude,
                location.longitude,
                alarm.latitude,
                alarm.longitude,
            )
            updatedDistances[alarm.id] = distance
            if (distance < closestDist) {
                closestDist = distance
                closestAlarm = alarm
            }

            // Pre-arrival heads-up alert at 2x radius (once per arm cycle)
            if (alarm.enablePreAlert && !alarm.preAlertTriggered &&
                distance > alarm.radiusMeters && distance <= alarm.radiusMeters * 2.0
            ) {
                serviceScope.launch {
                    app.alarmRepository.setPreAlertTriggered(alarm.id, true)
                }
                NotificationHelper.showPreAlertNotification(this, alarm, distance, useMetricUnits)
            }

            // Backup trigger in case GeofencingClient is delayed by battery optimization
            if (distance <= alarm.radiusMeters) {
                triggerArrivalAlarm(alarm, distance)
            }
        }

        val initialMap = LiveTripTracker.state.value.initialDistanceByAlarmId.toMutableMap()
        updatedDistances.forEach { (id, dist) ->
            if (!initialMap.containsKey(id)) {
                initialMap[id] = dist
            }
        }

        LiveTripTracker.update {
            it.copy(
                isTracking = true,
                primaryAlarmId = closestAlarm?.id,
                distanceByAlarmId = updatedDistances,
                initialDistanceByAlarmId = initialMap,
                currentLat = location.latitude,
                currentLon = location.longitude,
                currentSpeedMps = speedMps,
                lastUpdatedMillis = System.currentTimeMillis(),
            )
        }

        closestAlarm?.let { alarm ->
            val startDist = initialMap[alarm.id] ?: closestDist
            val remainingToEdge = (closestDist - alarm.radiusMeters).coerceAtLeast(0.0)
            val totalToEdge = (startDist - alarm.radiusMeters).coerceAtLeast(1.0)
            val progress = (((totalToEdge - remainingToEdge) / totalToEdge) * 100.0).toInt().coerceIn(0, 100)
            val etaMinutes = GeoUtils.estimateEtaMinutes(closestDist, speedMps, alarm.transitMode)
            val notification = NotificationHelper.buildTrackingNotification(
                context = this,
                alarmName = alarm.name,
                distanceText = GeoUtils.formatDistance(closestDist, useMetricUnits),
                etaText = GeoUtils.formatEta(etaMinutes),
                radiusText = GeoUtils.formatRadiusShort(alarm.radiusMeters, useMetricUnits),
                progressPercent = progress,
                activeCount = alarms.size,
            )
            if (GeoUtils.hasNotificationPermission(this)) {
                val nm = getSystemService(android.app.NotificationManager::class.java)
                nm?.notify(NotificationHelper.NOTIFICATION_ID_TRACKING, notification)
            }
        }
    }

    private fun triggerArrivalAlarm(alarm: StopAlarm, distanceMeters: Double) {
        if (AlarmPlayer.ringingAlarmId.value == alarm.id) return
        val app = application as StopWakeApp
        app.geofenceManager.removeAlarmGeofence(alarm.id)
        serviceScope.launch {
            app.alarmRepository.markTriggered(alarm.id)
            val prefs = app.preferencesRepository.preferences.first()
            escalateVolume = prefs.escalateVolume
        }
        AlarmPlayer.startAlarm(
            context = this,
            alarmId = alarm.id,
            soundType = alarm.alertSoundType,
            vibrationPattern = alarm.vibrationPattern,
            volumePercent = alarm.ringVolumePercent,
            escalateVolume = escalateVolume,
        )
        NotificationHelper.showWakeAlarmNotification(this, alarm, distanceMeters, isTest = false)
        startActivity(
            Intent(this, AlarmRingingActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(NotificationHelper.EXTRA_ALARM_ID, alarm.id)
                putExtra(NotificationHelper.EXTRA_ALARM_NAME, alarm.name)
                putExtra(NotificationHelper.EXTRA_CUSTOM_MESSAGE, alarm.customMessage)
                putExtra(NotificationHelper.EXTRA_DISTANCE_METERS, distanceMeters)
            },
        )
    }

    companion object {
        private const val ACTION_STOP_SERVICE = "com.example.stopwake.ACTION_STOP_SERVICE"

        fun start(context: Context) {
            if (!GeoUtils.hasAnyLocationPermission(context)) return
            val intent = Intent(context, TripTrackingService::class.java)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, TripTrackingService::class.java))
            }
        }
    }
}
