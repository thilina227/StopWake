package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class TransitMode(val label: String, val averageSpeedKmh: Float) {
    TRAIN("Train", 72f),
    BUS("Bus", 42f),
    CAR("Road Trip", 68f),
    WALK("Walk", 5f),
}

enum class AlertSoundType(val label: String, val description: String) {
    ALARM_URGENT("Wake Siren", "Loops loudly like a classic alarm"),
    TRANSIT_BELL("Station Bell", "Crisp chime alert tone"),
    GENTLE_CHIME("Soft Chime", "Gentle wake-up ringtone"),
    SILENT_VIBRATE("Vibrate Only", "No audio — strong haptic wake"),
}

enum class VibrationPattern(val label: String, val timings: LongArray) {
    HEARTBEAT("Heartbeat", longArrayOf(0, 180, 120, 180, 500)),
    RAPID_PULSE("Urgent Pulse", longArrayOf(0, 220, 100, 220, 100, 220, 400)),
    LONG_WAVE("Long Wave", longArrayOf(0, 700, 300)),
    GENTLE_TAP("Gentle Tap", longArrayOf(0, 120, 600)),
}

enum class ThemeMode(val label: String) {
    DARK("Night"),
    LIGHT("Dawn"),
    SYSTEM("System"),
}

@Entity(tableName = "stop_alarms")
data class StopAlarm(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Int = 1000,
    val transitMode: TransitMode = TransitMode.TRAIN,
    val isActive: Boolean = false,
    val alertSoundType: AlertSoundType = AlertSoundType.ALARM_URGENT,
    val vibrationPattern: VibrationPattern = VibrationPattern.RAPID_PULSE,
    val customMessage: String = "Approaching your stop — time to wake up and gather your bags!",
    val enablePreAlert: Boolean = true,
    val preAlertTriggered: Boolean = false,
    val ringVolumePercent: Int = 90,
    val snoozeMinutes: Int = 5,
    val lastTriggeredAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)
