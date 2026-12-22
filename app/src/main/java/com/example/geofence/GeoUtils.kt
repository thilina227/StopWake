package com.example.geofence

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.TransitMode
import java.util.Locale
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object GeoUtils {
    private const val EARTH_RADIUS_METERS = 6_371_000.0
    private const val METERS_PER_MILE = 1609.344
    private const val METERS_PER_FOOT = 0.3048

    /** Generates a geographically accurate GeoJSON Polygon ring around [lat]/[lon]. */
    fun buildGeofencePolygonGeoJson(
        lat: Double,
        lon: Double,
        radiusMeters: Double,
        steps: Int = 64,
    ): String {
        val angularDistance = radiusMeters.coerceAtLeast(10.0) / EARTH_RADIUS_METERS
        val latRad = Math.toRadians(lat)
        val lonRad = Math.toRadians(lon)
        val sinLat = sin(latRad)
        val cosLat = cos(latRad)
        val sinAng = sin(angularDistance)
        val cosAng = cos(angularDistance)

        val coords = StringBuilder("[")
        for (i in 0..steps) {
            val bearing = 2.0 * Math.PI * (i % steps) / steps
            val destLat = asin((sinLat * cosAng + cosLat * sinAng * cos(bearing)).coerceIn(-1.0, 1.0))
            val destLon = lonRad + atan2(
                sin(bearing) * sinAng * cosLat,
                cosAng - sinLat * sin(destLat),
            )
            if (i > 0) coords.append(",")
            coords.append(
                String.format(
                    Locale.US,
                    "[%.6f,%.6f]",
                    Math.toDegrees(destLon),
                    Math.toDegrees(destLat),
                ),
            )
        }
        coords.append("]")
        return """{"type":"Feature","geometry":{"type":"Polygon","coordinates":[$coords]}}"""
    }

    /** Generates a GeoJSON Point feature string for a pin or user marker. */
    fun buildPointGeoJson(lat: Double, lon: Double): String {
        return String.format(
            Locale.US,
            """{"type":"Feature","geometry":{"type":"Point","coordinates":[%.6f,%.6f]}}""",
            lon,
            lat,
        )
    }

    /** Computes great-circle distance in meters between two WGS84 coordinates. */
    fun haversineMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(rLat1) * cos(rLat2) * sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return EARTH_RADIUS_METERS * c
    }

    fun formatDistance(meters: Double, useMetric: Boolean): String {
        val safe = meters.coerceAtLeast(0.0)
        return if (useMetric) {
            if (safe < 1000.0) {
                "${safe.roundToInt()} m"
            } else {
                String.format(Locale.US, "%.1f km", safe / 1000.0)
            }
        } else {
            val miles = safe / METERS_PER_MILE
            if (miles < 0.2) {
                val feet = (safe / METERS_PER_FOOT).roundToInt()
                "$feet ft"
            } else {
                String.format(Locale.US, "%.1f mi", miles)
            }
        }
    }

    fun formatRadiusShort(radiusMeters: Int, useMetric: Boolean): String {
        return formatDistance(radiusMeters.toDouble(), useMetric)
    }

    fun estimateEtaMinutes(
        distanceMeters: Double,
        currentSpeedMps: Float?,
        mode: TransitMode,
    ): Int {
        val speedMps = when {
            currentSpeedMps != null && currentSpeedMps > 1.5f -> currentSpeedMps.toDouble()
            else -> (mode.averageSpeedKmh * 1000.0) / 3600.0
        }
        val seconds = (distanceMeters / speedMps).coerceAtLeast(0.0)
        return (seconds / 60.0).roundToInt()
    }

    fun formatEta(minutes: Int): String {
        return when {
            minutes <= 1 -> "< 1 min"
            minutes < 60 -> "$minutes min"
            else -> {
                val h = minutes / 60
                val m = minutes % 60
                if (m == 0) "${h}h" else "${h}h ${m}m"
            }
        }
    }

    fun formatCoordinates(lat: Double, lon: Double): String {
        val ns = if (lat >= 0) "N" else "S"
        val ew = if (lon >= 0) "E" else "W"
        return String.format(Locale.US, "%.4f°%s, %.4f°%s", kotlin.math.abs(lat), ns, kotlin.math.abs(lon), ew)
    }

    fun hasFineLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasAnyLocationPermission(context: Context): Boolean {
        return hasFineLocationPermission(context) ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasBackgroundLocationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            hasAnyLocationPermission(context)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}
