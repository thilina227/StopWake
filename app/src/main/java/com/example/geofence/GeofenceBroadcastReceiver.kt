package com.example.geofence

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.StopWakeApp
import com.example.ui.alarm.AlarmRingingActivity
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Receives Google Play Services GeofencingClient transition events and launches the wake alarm. */
class GeofenceBroadcastReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val event = GeofencingEvent.fromIntent(intent) ?: return
        if (event.hasError()) return

        val transition = event.geofenceTransition
        if (transition != Geofence.GEOFENCE_TRANSITION_ENTER &&
            transition != Geofence.GEOFENCE_TRANSITION_DWELL
        ) {
            return
        }

        val triggeredIds = event.triggeringGeofences
            ?.mapNotNull { it.requestId.toLongOrNull() }
            ?: return

        val pendingResult = goAsync()
        val app = context.applicationContext as StopWakeApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = app.preferencesRepository.preferences.first()
                for (id in triggeredIds) {
                    val alarm = app.alarmRepository.getById(id) ?: continue
                    if (!alarm.isActive) continue
                    if (AlarmPlayer.ringingAlarmId.value == alarm.id) continue

                    val dist = event.triggeringLocation?.let { loc ->
                        GeoUtils.haversineMeters(
                            loc.latitude,
                            loc.longitude,
                            alarm.latitude,
                            alarm.longitude,
                        )
                    } ?: alarm.radiusMeters.toDouble()

                    app.geofenceManager.removeAlarmGeofence(alarm.id)
                    app.alarmRepository.markTriggered(alarm.id)

                    AlarmPlayer.startAlarm(
                        context = app,
                        alarmId = alarm.id,
                        soundType = alarm.alertSoundType,
                        vibrationPattern = alarm.vibrationPattern,
                        volumePercent = alarm.ringVolumePercent,
                        escalateVolume = prefs.escalateVolume,
                    )
                    NotificationHelper.showWakeAlarmNotification(app, alarm, dist, isTest = false)
                    app.startActivity(
                        Intent(app, AlarmRingingActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            putExtra(NotificationHelper.EXTRA_ALARM_ID, alarm.id)
                            putExtra(NotificationHelper.EXTRA_ALARM_NAME, alarm.name)
                            putExtra(NotificationHelper.EXTRA_CUSTOM_MESSAGE, alarm.customMessage)
                            putExtra(NotificationHelper.EXTRA_DISTANCE_METERS, dist)
                        },
                    )
                    break
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
