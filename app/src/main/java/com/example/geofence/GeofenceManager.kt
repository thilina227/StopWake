package com.example.geofence

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.data.StopAlarm
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingClient
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices

/** Registers and removes Google Play Services GeofencingClient zones for saved StopAlarms. */
class GeofenceManager(private val context: Context) {
    private val geofencingClient: GeofencingClient =
        LocationServices.getGeofencingClient(context.applicationContext)

    private fun geofencePendingIntent(): PendingIntent {
        val intent = Intent(context.applicationContext, GeofenceBroadcastReceiver::class.java)
        val flags = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        return PendingIntent.getBroadcast(context.applicationContext, 9001, intent, flags)
    }

    @SuppressLint("MissingPermission")
    fun registerAlarmGeofence(alarm: StopAlarm, onComplete: ((Boolean) -> Unit)? = null) {
        if (!GeoUtils.hasFineLocationPermission(context)) {
            onComplete?.invoke(false)
            return
        }

        val geofence = Geofence.Builder()
            .setRequestId(alarm.id.toString())
            .setCircularRegion(
                alarm.latitude,
                alarm.longitude,
                alarm.radiusMeters.toFloat().coerceAtLeast(100f),
            )
            .setExpirationDuration(Geofence.NEVER_EXPIRE)
            .setTransitionTypes(
                Geofence.GEOFENCE_TRANSITION_ENTER or Geofence.GEOFENCE_TRANSITION_DWELL,
            )
            .setLoiteringDelay(5_000)
            .setNotificationResponsiveness(5_000)
            .build()

        val request = GeofencingRequest.Builder()
            .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
            .addGeofence(geofence)
            .build()

        runCatching {
            geofencingClient.addGeofences(request, geofencePendingIntent())
                .addOnSuccessListener { onComplete?.invoke(true) }
                .addOnFailureListener { onComplete?.invoke(false) }
        }.onFailure {
            onComplete?.invoke(false)
        }
    }

    fun removeAlarmGeofence(alarmId: Long) {
        runCatching {
            geofencingClient.removeGeofences(listOf(alarmId.toString()))
        }
    }

    fun removeAllGeofences() {
        runCatching {
            geofencingClient.removeGeofences(geofencePendingIntent())
        }
    }
}
