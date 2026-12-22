package com.example.geofence

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.StopAlarm
import com.example.ui.alarm.AlarmRingingActivity

object NotificationHelper {
    const val CHANNEL_TRACKING = "stopwake_tracking"
    const val CHANNEL_APPROACHING = "stopwake_approaching"
    const val CHANNEL_ALARM = "stopwake_alarm_urgent"

    const val NOTIFICATION_ID_TRACKING = 1001
    const val NOTIFICATION_ID_APPROACHING_BASE = 2000
    const val NOTIFICATION_ID_ALARM_BASE = 3000

    const val ACTION_DISMISS = "com.example.stopwake.ACTION_DISMISS"
    const val ACTION_SNOOZE = "com.example.stopwake.ACTION_SNOOZE"
    const val ACTION_STOP_TRIP = "com.example.stopwake.ACTION_STOP_TRIP"

    const val EXTRA_ALARM_ID = "extra_alarm_id"
    const val EXTRA_ALARM_NAME = "extra_alarm_name"
    const val EXTRA_CUSTOM_MESSAGE = "extra_custom_message"
    const val EXTRA_IS_TEST = "extra_is_test"
    const val EXTRA_DISTANCE_METERS = "extra_distance_meters"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val trackingChannel = NotificationChannel(
            CHANNEL_TRACKING,
            context.getString(R.string.notification_channel_tracking_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notification_channel_tracking_desc)
            setShowBadge(false)
            enableVibration(false)
        }

        val approachingChannel = NotificationChannel(
            CHANNEL_APPROACHING,
            context.getString(R.string.notification_channel_approaching_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notification_channel_approaching_desc)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 180, 100, 180)
        }

        val alarmChannel = NotificationChannel(
            CHANNEL_ALARM,
            context.getString(R.string.notification_channel_alarm_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notification_channel_alarm_desc)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 280, 120, 280, 120, 280)
            // Sound is played directly by AlarmPlayer so per-stop sound & volume escalation work.
            setSound(null, null)
        }

        manager.createNotificationChannels(listOf(trackingChannel, approachingChannel, alarmChannel))
    }

    fun buildTrackingNotification(
        context: Context,
        alarmName: String,
        distanceText: String,
        etaText: String,
        radiusText: String,
        progressPercent: Int,
        activeCount: Int,
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            context,
            10,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = PendingIntent.getBroadcast(
            context,
            11,
            Intent(context, AlarmActionReceiver::class.java).apply { action = ACTION_STOP_TRIP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = if (activeCount > 1) {
            "Monitoring $activeCount stops · $alarmName"
        } else {
            "Watching: $alarmName"
        }
        val content = "$distanceText away · ETA $etaText (alerts at $radiusText)"

        return NotificationCompat.Builder(context, CHANNEL_TRACKING)
            .setSmallIcon(R.drawable.ic_stat_radar)
            .setContentTitle(title)
            .setContentText(content)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setProgress(100, progressPercent.coerceIn(0, 100), false)
            .setContentIntent(openIntent)
            .addAction(0, context.getString(R.string.action_stop_trip), stopIntent)
            .build()
    }

    fun showPreAlertNotification(
        context: Context,
        alarm: StopAlarm,
        distanceMeters: Double,
        useMetric: Boolean,
    ) {
        if (!GeoUtils.hasNotificationPermission(context)) return
        val distText = GeoUtils.formatDistance(distanceMeters, useMetric)
        val openIntent = PendingIntent.getActivity(
            context,
            (200 + alarm.id).toInt(),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_APPROACHING)
            .setSmallIcon(R.drawable.ic_stat_radar)
            .setContentTitle("Heads up: approaching ${alarm.name}")
            .setContentText("You are $distText away. Main alarm triggers at ${GeoUtils.formatRadiusShort(alarm.radiusMeters, useMetric)}.")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "You are $distText from ${alarm.name}. ${alarm.customMessage} Full alarm triggers inside ${GeoUtils.formatRadiusShort(alarm.radiusMeters, useMetric)}.",
                ),
            )
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context)
                .notify((NOTIFICATION_ID_APPROACHING_BASE + alarm.id).toInt(), notification)
        }
    }

    fun showWakeAlarmNotification(
        context: Context,
        alarm: StopAlarm,
        distanceMeters: Double,
        isTest: Boolean = false,
    ) {
        val fullScreenIntent = Intent(context, AlarmRingingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_ALARM_ID, alarm.id)
            putExtra(EXTRA_ALARM_NAME, alarm.name)
            putExtra(EXTRA_CUSTOM_MESSAGE, alarm.customMessage)
            putExtra(EXTRA_IS_TEST, isTest)
            putExtra(EXTRA_DISTANCE_METERS, distanceMeters)
        }

        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            (300 + alarm.id).toInt(),
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val dismissIntent = PendingIntent.getBroadcast(
            context,
            (400 + alarm.id).toInt(),
            Intent(context, AlarmActionReceiver::class.java).apply {
                action = ACTION_DISMISS
                putExtra(EXTRA_ALARM_ID, alarm.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val snoozeIntent = PendingIntent.getBroadcast(
            context,
            (500 + alarm.id).toInt(),
            Intent(context, AlarmActionReceiver::class.java).apply {
                action = ACTION_SNOOZE
                putExtra(EXTRA_ALARM_ID, alarm.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = if (isTest) "Test Alarm: ${alarm.name}" else "Wake up! Arriving at ${alarm.name}"
        val body = alarm.customMessage.ifBlank { "You entered your geofence zone. Prepare to get off!" }

        val notification = NotificationCompat.Builder(context, CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_stat_radar)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .addAction(0, context.getString(R.string.action_dismiss), dismissIntent)
            .addAction(0, "Snooze ${alarm.snoozeMinutes}m", snoozeIntent)
            .build()

        if (GeoUtils.hasNotificationPermission(context)) {
            runCatching {
                NotificationManagerCompat.from(context)
                    .notify((NOTIFICATION_ID_ALARM_BASE + alarm.id).toInt(), notification)
            }
        }
    }

    fun cancelAlarmNotification(context: Context, alarmId: Long) {
        NotificationManagerCompat.from(context)
            .cancel((NOTIFICATION_ID_ALARM_BASE + alarmId).toInt())
    }

    fun cancelTrackingNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_TRACKING)
    }
}
