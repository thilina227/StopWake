package com.example.ui.viewmodel

import android.annotation.SuppressLint
import android.app.Application
import android.content.Intent
import android.location.Address
import android.location.Geocoder
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.StopWakeApp
import com.example.data.AlertSoundType
import com.example.data.StopAlarm
import com.example.data.ThemeMode
import com.example.data.TransitMode
import com.example.data.UserPreferences
import com.example.data.VibrationPattern
import com.example.geofence.AlarmPlayer
import com.example.geofence.GeoUtils
import com.example.geofence.LiveTripState
import com.example.geofence.LiveTripTracker
import com.example.geofence.NotificationHelper
import com.example.geofence.TripTrackingService
import com.example.ui.alarm.AlarmRingingActivity
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.coroutines.resume

data class PlaceResult(
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as StopWakeApp
    private val alarmRepo = app.alarmRepository
    private val prefsRepo = app.preferencesRepository
    private val geofenceManager = app.geofenceManager
    private val fusedClient = LocationServices.getFusedLocationProviderClient(app)

    val alarms: StateFlow<List<StopAlarm>> = alarmRepo.allAlarms.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserPreferences(),
    )

    val liveTrip: StateFlow<LiveTripState> = LiveTripTracker.state

    private val _searchResults = MutableStateFlow<List<PlaceResult>>(emptyList())
    val searchResults: StateFlow<List<PlaceResult>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _searchError = MutableStateFlow<String?>(null)
    val searchError: StateFlow<String?> = _searchError.asStateFlow()

    private val _userLatLng = MutableStateFlow<Pair<Double, Double>?>(null)
    val userLatLng: StateFlow<Pair<Double, Double>?> = _userLatLng.asStateFlow()

    private val _events = MutableSharedFlow<String>()
    val events = _events.asSharedFlow()

    private var searchJob: Job? = null

    init {
        fetchLastKnownLocation()
    }

    @SuppressLint("MissingPermission")
    fun fetchLastKnownLocation() {
        if (!GeoUtils.hasAnyLocationPermission(app)) return
        runCatching {
            fusedClient.lastLocation.addOnSuccessListener { location ->
                if (location != null) {
                    _userLatLng.value = location.latitude to location.longitude
                }
            }
        }
    }

    suspend fun getAlarmById(id: Long): StopAlarm? = alarmRepo.getById(id)

    fun saveAlarm(alarm: StopAlarm, armImmediately: Boolean, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            val savedId = alarmRepo.save(alarm.copy(isActive = armImmediately, preAlertTriggered = false))
            val saved = alarm.copy(id = savedId, isActive = armImmediately)
            if (armImmediately) {
                if (GeoUtils.hasFineLocationPermission(app)) {
                    geofenceManager.registerAlarmGeofence(saved)
                    TripTrackingService.start(app)
                    _events.emit("Geofence armed for ${saved.name}")
                } else {
                    _events.emit("Saved ${saved.name} — grant location to arm geofence")
                }
            } else {
                geofenceManager.removeAlarmGeofence(savedId)
                syncServiceState()
                _events.emit("Saved ${saved.name}")
            }
            onSaved()
        }
    }

    fun toggleAlarmActive(alarm: StopAlarm, active: Boolean) {
        viewModelScope.launch {
            if (active && !GeoUtils.hasAnyLocationPermission(app)) {
                _events.emit("Enable location permission to arm geofence alarms")
                return@launch
            }
            alarmRepo.setActive(alarm.id, active)
            if (active) {
                geofenceManager.registerAlarmGeofence(alarm.copy(isActive = true))
                TripTrackingService.start(app)
                _events.emit("Armed ${alarm.name}")
            } else {
                geofenceManager.removeAlarmGeofence(alarm.id)
                syncServiceState()
                _events.emit("Paused ${alarm.name}")
            }
        }
    }

    fun deleteAlarm(alarm: StopAlarm) {
        viewModelScope.launch {
            geofenceManager.removeAlarmGeofence(alarm.id)
            alarmRepo.delete(alarm.id)
            NotificationHelper.cancelAlarmNotification(app, alarm.id)
            syncServiceState()
            _events.emit("Deleted ${alarm.name}")
        }
    }

    fun stopAllActiveTrips() {
        viewModelScope.launch {
            val active = alarmRepo.getActiveAlarms()
            active.forEach {
                alarmRepo.setActive(it.id, false)
                geofenceManager.removeAlarmGeofence(it.id)
            }
            TripTrackingService.stop(app)
            NotificationHelper.cancelTrackingNotification(app)
            _events.emit("Trip monitoring stopped")
        }
    }

    private suspend fun syncServiceState() {
        if (alarmRepo.getActiveAlarms().isEmpty()) {
            TripTrackingService.stop(app)
            NotificationHelper.cancelTrackingNotification(app)
        }
    }

    fun searchPlaces(rawQuery: String) {
        searchJob?.cancel()
        val query = rawQuery.trim()
        if (query.length < 2) {
            _searchResults.value = emptyList()
            _searchError.value = null
            _isSearching.value = false
            return
        }
        searchJob = viewModelScope.launch {
            _isSearching.value = true
            _searchError.value = null
            // Respect OpenStreetMap Nominatim's 1 req/sec usage limit
            delay(450L)
            val result = geocodeWithFallback(query)
            _isSearching.value = false
            result.fold(
                onSuccess = { list ->
                    _searchResults.value = list
                    if (list.isEmpty()) {
                        _searchError.value = "No matching places found"
                    }
                },
                onFailure = {
                    _searchResults.value = emptyList()
                    _searchError.value = "Place lookup unavailable offline — tap the map directly"
                },
            )
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        _searchResults.value = emptyList()
        _searchError.value = null
        _isSearching.value = false
    }

    fun previewSound(soundType: AlertSoundType, volumePercent: Int) {
        AlarmPlayer.previewSound(app, soundType, volumePercent)
    }

    fun previewVibration(pattern: VibrationPattern) {
        AlarmPlayer.previewVibration(app, pattern)
    }

    fun triggerTestAlarm(alarm: StopAlarm? = null) {
        val sample = alarm ?: StopAlarm(
            id = 9999L,
            name = "Central Station",
            address = "Downtown Transit Hub",
            latitude = _userLatLng.value?.first ?: 40.7527,
            longitude = _userLatLng.value?.second ?: -73.9772,
            radiusMeters = preferences.value.defaultRadiusMeters,
            transitMode = TransitMode.TRAIN,
            alertSoundType = AlertSoundType.ALARM_URGENT,
            vibrationPattern = VibrationPattern.RAPID_PULSE,
            customMessage = "Test alert: your stop is right ahead — gather your bags!",
            ringVolumePercent = 85,
            snoozeMinutes = preferences.value.defaultSnoozeMinutes,
        )
        AlarmPlayer.startAlarm(
            context = app,
            alarmId = sample.id,
            soundType = sample.alertSoundType,
            vibrationPattern = sample.vibrationPattern,
            volumePercent = sample.ringVolumePercent,
            escalateVolume = preferences.value.escalateVolume,
        )
        NotificationHelper.showWakeAlarmNotification(
            context = app,
            alarm = sample,
            distanceMeters = sample.radiusMeters.toDouble(),
            isTest = true,
        )
        app.startActivity(
            Intent(app, AlarmRingingActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(NotificationHelper.EXTRA_ALARM_ID, sample.id)
                putExtra(NotificationHelper.EXTRA_ALARM_NAME, sample.name)
                putExtra(NotificationHelper.EXTRA_CUSTOM_MESSAGE, sample.customMessage)
                putExtra(NotificationHelper.EXTRA_IS_TEST, true)
                putExtra(NotificationHelper.EXTRA_DISTANCE_METERS, sample.radiusMeters.toDouble())
            },
        )
    }

    fun setUseMetricUnits(metric: Boolean) {
        viewModelScope.launch { prefsRepo.setUseMetricUnits(metric) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setDefaultRadiusMeters(radius: Int) {
        viewModelScope.launch { prefsRepo.setDefaultRadiusMeters(radius) }
    }

    fun setDefaultSnoozeMinutes(minutes: Int) {
        viewModelScope.launch { prefsRepo.setDefaultSnoozeMinutes(minutes) }
    }

    fun setEscalateVolume(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setEscalateVolume(enabled) }
    }

    private suspend fun geocodeWithFallback(query: String): Result<List<PlaceResult>> {
        val localResult = geocodeViaAndroid(query)
        val localPlaces = localResult.getOrDefault(emptyList())
        if (localPlaces.isNotEmpty()) {
            return Result.success(localPlaces)
        }
        val nominatimResult = searchNominatim(query)
        return if (nominatimResult.isSuccess) nominatimResult else localResult
    }

    private suspend fun geocodeViaAndroid(query: String): Result<List<PlaceResult>> {
        if (!Geocoder.isPresent()) {
            return Result.failure(IllegalStateException("Geocoder unavailable"))
        }
        return runCatching {
            val geocoder = Geocoder(app, Locale.getDefault())
            val addresses: List<Address> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocationName(query, 6) { results ->
                        if (cont.isActive) cont.resume(results)
                    }
                }
            } else {
                withContext(Dispatchers.IO) {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocationName(query, 6).orEmpty()
                }
            }
            addresses.mapNotNull { addr ->
                val title = addr.featureName?.takeIf { it.isNotBlank() }
                    ?: addr.locality
                    ?: addr.subAdminArea
                    ?: query
                val full = addr.getAddressLine(0)?.takeIf { it.isNotBlank() }
                    ?: listOfNotNull(addr.locality, addr.adminArea, addr.countryName).joinToString(", ")
                PlaceResult(
                    name = title,
                    address = full,
                    latitude = addr.latitude,
                    longitude = addr.longitude,
                )
            }
        }
    }

    private var lastNominatimRequestMs = 0L

    private suspend fun searchNominatim(query: String): Result<List<PlaceResult>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val now = System.currentTimeMillis()
                val waitMs = 1100L - (now - lastNominatimRequestMs)
                if (waitMs > 0L) delay(waitMs)
                lastNominatimRequestMs = System.currentTimeMillis()

                val encoded = URLEncoder.encode(query, Charsets.UTF_8.name())
                val url = URL("https://nominatim.openstreetmap.org/search?q=$encoded&format=jsonv2&limit=6&addressdetails=0")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6_000
                    readTimeout = 6_000
                    setRequestProperty("User-Agent", "StopWake/1.0 (open-source location wake alarm)")
                    setRequestProperty("Accept", "application/json")
                }
                try {
                    val code = conn.responseCode
                    if (code !in 200..299) {
                        error("Nominatim HTTP $code")
                    }
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val array = JSONArray(body)
                    buildList {
                        for (i in 0 until array.length()) {
                            val obj = array.getJSONObject(i)
                            val displayName = obj.optString("display_name").trim()
                            val shortName = obj.optString("name").trim()
                                .ifBlank { displayName.substringBefore(",").trim() }
                                .ifBlank { query }
                            val lat = obj.optString("lat").toDoubleOrNull() ?: continue
                            val lon = obj.optString("lon").toDoubleOrNull() ?: continue
                            add(
                                PlaceResult(
                                    name = shortName,
                                    address = displayName,
                                    latitude = lat,
                                    longitude = lon,
                                ),
                            )
                        }
                    }
                } finally {
                    conn.disconnect()
                }
            }
        }
}
