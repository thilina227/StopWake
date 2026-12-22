package com.example.geofence

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.StopWakeApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Re-registers active geofences and resumes live tracking after a device reboot. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as StopWakeApp
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val active = app.alarmRepository.getActiveAlarms()
                if (active.isNotEmpty() && GeoUtils.hasFineLocationPermission(app)) {
                    active.forEach { app.geofenceManager.registerAlarmGeofence(it) }
                    TripTrackingService.start(app)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
