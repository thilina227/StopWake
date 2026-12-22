package com.example.geofence

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import com.example.StopWakeApp
import com.example.ui.alarm.AlarmRingingActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Handles Dismiss, Snooze, and Stop Trip actions from StopWake notifications. */
class AlarmActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as StopWakeApp
        val alarmId = intent.getLongExtra(NotificationHelper.EXTRA_ALARM_ID, -1L)

        when (intent.action) {
            NotificationHelper.ACTION_DISMISS -> {
                AlarmPlayer.stop()
                if (alarmId > 0) {
                    NotificationHelper.cancelAlarmNotification(context, alarmId)
                }
            }

            NotificationHelper.ACTION_SNOOZE -> {
                AlarmPlayer.stop()
                if (alarmId > 0) {
                    NotificationHelper.cancelAlarmNotification(context, alarmId)
                    val pendingResult = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val alarm = app.alarmRepository.getById(alarmId)
                            val snoozeMs = ((alarm?.snoozeMinutes ?: 5).coerceIn(1, 15)) * 60_000L
                            val prefs = app.preferencesRepository.preferences.first()
                            if (alarm != null) {
                                Handler(Looper.getMainLooper()).postDelayed({
                                    AlarmPlayer.startAlarm(
                                        context = app,
                                        alarmId = alarm.id,
                                        soundType = alarm.alertSoundType,
                                        vibrationPattern = alarm.vibrationPattern,
                                        volumePercent = alarm.ringVolumePercent,
                                        escalateVolume = prefs.escalateVolume,
                                    )
                                    NotificationHelper.showWakeAlarmNotification(
                                        app,
                                        alarm,
                                        alarm.radiusMeters.toDouble(),
                                    )
                                    app.startActivity(
                                        Intent(app, AlarmRingingActivity::class.java).apply {
                                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                            putExtra(NotificationHelper.EXTRA_ALARM_ID, alarm.id)
                                            putExtra(NotificationHelper.EXTRA_ALARM_NAME, alarm.name)
                                            putExtra(
                                                NotificationHelper.EXTRA_CUSTOM_MESSAGE,
                                                alarm.customMessage,
                                            )
                                        },
                                    )
                                }, snoozeMs)
                            }
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            }

            NotificationHelper.ACTION_STOP_TRIP -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val active = app.alarmRepository.getActiveAlarms()
                        active.forEach { alarm ->
                            app.alarmRepository.setActive(alarm.id, false)
                            app.geofenceManager.removeAlarmGeofence(alarm.id)
                        }
                        TripTrackingService.stop(app)
                        NotificationHelper.cancelTrackingNotification(app)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }
}
