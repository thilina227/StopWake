package com.example.geofence

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LiveTripState(
    val isTracking: Boolean = false,
    val primaryAlarmId: Long? = null,
    val distanceByAlarmId: Map<Long, Double> = emptyMap(),
    val initialDistanceByAlarmId: Map<Long, Double> = emptyMap(),
    val currentLat: Double? = null,
    val currentLon: Double? = null,
    val currentSpeedMps: Float? = null,
    val lastUpdatedMillis: Long = 0L,
)

/** Shared in-process state bridging TripTrackingService GPS updates to the Compose UI. */
object LiveTripTracker {
    private val _state = MutableStateFlow(LiveTripState())
    val state: StateFlow<LiveTripState> = _state.asStateFlow()

    fun update(transform: (LiveTripState) -> LiveTripState) {
        _state.value = transform(_state.value)
    }

    fun clear() {
        _state.value = LiveTripState()
    }
}
