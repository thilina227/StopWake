package com.example.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.geofence.GeoUtils
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleOpacity
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.fillColor
import org.maplibre.android.style.layers.PropertyFactory.fillOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineDasharray
import org.maplibre.android.style.layers.PropertyFactory.lineOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.sources.GeoJsonSource
import kotlin.math.ln

private const val STYLE_OPENFREEMAP_DARK = "https://tiles.openfreemap.org/styles/fiord"
private const val STYLE_OPENFREEMAP_LIGHT = "https://tiles.openfreemap.org/styles/liberty"

private const val SRC_PRE_ALERT = "src_pre_alert_zone"
private const val SRC_GEOFENCE = "src_geofence_zone"
private const val SRC_PIN = "src_selected_pin"
private const val SRC_USER = "src_user_location"

private const val LAYER_PRE_ALERT_FILL = "layer_pre_alert_fill"
private const val LAYER_PRE_ALERT_LINE = "layer_pre_alert_line"
private const val LAYER_GEOFENCE_FILL = "layer_geofence_fill"
private const val LAYER_GEOFENCE_LINE = "layer_geofence_line"
private const val LAYER_USER_HALO = "layer_user_halo"
private const val LAYER_USER_DOT = "layer_user_dot"
private const val LAYER_PIN_HALO = "layer_pin_halo"
private const val LAYER_PIN_CORE = "layer_pin_core"

/**
 * Open-source OpenStreetMap vector map picker powered by MapLibre Native + OpenFreeMap tiles.
 * Requires zero API keys. Isolated behind a clean composable signature so an optional
 * Google Maps provider can be swapped in later without touching screen logic.
 */
@Composable
fun OpenMapPicker(
    selectedLat: Double,
    selectedLon: Double,
    userLatLng: Pair<Double, Double>?,
    radiusMeters: Int,
    enablePreAlert: Boolean,
    darkMap: Boolean,
    onLocationPicked: (Double, Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnPicked by rememberUpdatedState(onLocationPicked)

    val tealArgb = MaterialTheme.colorScheme.secondary.toArgb()
    val amberArgb = MaterialTheme.colorScheme.primary.toArgb()
    val styleUrl = if (darkMap) STYLE_OPENFREEMAP_DARK else STYLE_OPENFREEMAP_LIGHT

    val mapView = remember {
        MapLibre.getInstance(context.applicationContext)
        MapView(context).apply { onCreate(null) }
    }
    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var activeStyle by remember { mutableStateOf<Style?>(null) }
    var loadedStyleUrl by remember { mutableStateOf<String?>(null) }

    // Wire MapView lifecycle cleanly to Compose host lifecycle
    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    // Apply OpenFreeMap style when initially ready or when dark/light mode changes
    LaunchedEffect(mapRef, styleUrl) {
        val map = mapRef ?: return@LaunchedEffect
        if (loadedStyleUrl == styleUrl && activeStyle != null) return@LaunchedEffect
        activeStyle = null
        map.setStyle(Style.Builder().fromUri(styleUrl)) { style ->
            setupGeofenceLayers(style, tealArgb, amberArgb)
            loadedStyleUrl = styleUrl
            activeStyle = style
        }
    }

    // Keep geofence polygons, pin beacon, and user dot synced with state
    LaunchedEffect(activeStyle, selectedLat, selectedLon, radiusMeters, enablePreAlert, userLatLng) {
        val style = activeStyle ?: return@LaunchedEffect
        updateGeofenceSources(
            style = style,
            lat = selectedLat,
            lon = selectedLon,
            radiusMeters = radiusMeters,
            enablePreAlert = enablePreAlert,
            userLatLng = userLatLng,
        )
    }

    // Smoothly frame the selected destination and geofence radius
    LaunchedEffect(mapRef, selectedLat, selectedLon, radiusMeters) {
        val map = mapRef ?: return@LaunchedEffect
        val zoom = (15.6 - ln(radiusMeters.coerceAtLeast(300) / 260.0) / ln(2.0)).coerceIn(9.2, 15.8)
        val camera = CameraPosition.Builder()
            .target(LatLng(selectedLat, selectedLon))
            .zoom(zoom)
            .build()
        map.animateCamera(CameraUpdateFactory.newCameraPosition(camera), 420)
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            factory = {
                mapView.apply {
                    getMapAsync { map ->
                        map.uiSettings.isAttributionEnabled = false
                        map.uiSettings.isLogoEnabled = false
                        map.uiSettings.isCompassEnabled = true
                        map.uiSettings.isRotateGesturesEnabled = false

                        val initialZoom =
                            (15.6 - ln(radiusMeters.coerceAtLeast(300) / 260.0) / ln(2.0)).coerceIn(9.2, 15.8)
                        map.cameraPosition = CameraPosition.Builder()
                            .target(LatLng(selectedLat, selectedLon))
                            .zoom(initialZoom)
                            .build()

                        map.addOnMapClickListener { latLng ->
                            currentOnPicked(latLng.latitude, latLng.longitude)
                            true
                        }
                        map.addOnMapLongClickListener { latLng ->
                            currentOnPicked(latLng.latitude, latLng.longitude)
                            true
                        }
                        mapRef = map
                    }
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // OpenStreetMap + OpenFreeMap license attribution badge
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 10.dp, bottom = 10.dp),
        ) {
            Text(
                text = "© OpenStreetMap · OpenFreeMap",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

private fun setupGeofenceLayers(style: Style, tealArgb: Int, amberArgb: Int) {
    style.addSource(GeoJsonSource(SRC_PRE_ALERT))
    style.addSource(GeoJsonSource(SRC_GEOFENCE))
    style.addSource(GeoJsonSource(SRC_USER))
    style.addSource(GeoJsonSource(SRC_PIN))

    // 2x pre-arrival zone (dashed amber halo)
    style.addLayer(
        FillLayer(LAYER_PRE_ALERT_FILL, SRC_PRE_ALERT).withProperties(
            fillColor(amberArgb),
            fillOpacity(0.08f),
        ),
    )
    style.addLayer(
        LineLayer(LAYER_PRE_ALERT_LINE, SRC_PRE_ALERT).withProperties(
            lineColor(amberArgb),
            lineOpacity(0.55f),
            lineWidth(2f),
            lineDasharray(arrayOf(3f, 2f)),
        ),
    )

    // Primary geofence trigger zone (teal)
    style.addLayer(
        FillLayer(LAYER_GEOFENCE_FILL, SRC_GEOFENCE).withProperties(
            fillColor(tealArgb),
            fillOpacity(0.22f),
        ),
    )
    style.addLayer(
        LineLayer(LAYER_GEOFENCE_LINE, SRC_GEOFENCE).withProperties(
            lineColor(tealArgb),
            lineWidth(2.6f),
            lineOpacity(0.95f),
        ),
    )

    // Current user location beacon
    style.addLayer(
        CircleLayer(LAYER_USER_HALO, SRC_USER).withProperties(
            circleColor(tealArgb),
            circleOpacity(0.25f),
            circleRadius(14f),
        ),
    )
    style.addLayer(
        CircleLayer(LAYER_USER_DOT, SRC_USER).withProperties(
            circleColor(tealArgb),
            circleRadius(5.5f),
            circleStrokeColor(AndroidColor.WHITE),
            circleStrokeWidth(2f),
        ),
    )

    // Selected destination pin beacon
    style.addLayer(
        CircleLayer(LAYER_PIN_HALO, SRC_PIN).withProperties(
            circleColor(amberArgb),
            circleOpacity(0.28f),
            circleRadius(18f),
        ),
    )
    style.addLayer(
        CircleLayer(LAYER_PIN_CORE, SRC_PIN).withProperties(
            circleColor(amberArgb),
            circleRadius(8.5f),
            circleStrokeColor(AndroidColor.WHITE),
            circleStrokeWidth(2.5f),
        ),
    )
}

private fun updateGeofenceSources(
    style: Style,
    lat: Double,
    lon: Double,
    radiusMeters: Int,
    enablePreAlert: Boolean,
    userLatLng: Pair<Double, Double>?,
) {
    val emptyFeature = """{"type":"FeatureCollection","features":[]}"""

    style.getSourceAs<GeoJsonSource>(SRC_PRE_ALERT)?.setGeoJson(
        if (enablePreAlert) {
            GeoUtils.buildGeofencePolygonGeoJson(lat, lon, radiusMeters * 2.0)
        } else {
            emptyFeature
        },
    )
    style.getSourceAs<GeoJsonSource>(SRC_GEOFENCE)?.setGeoJson(
        GeoUtils.buildGeofencePolygonGeoJson(lat, lon, radiusMeters.toDouble()),
    )
    style.getSourceAs<GeoJsonSource>(SRC_PIN)?.setGeoJson(
        GeoUtils.buildPointGeoJson(lat, lon),
    )
    style.getSourceAs<GeoJsonSource>(SRC_USER)?.setGeoJson(
        if (userLatLng != null) {
            GeoUtils.buildPointGeoJson(userLatLng.first, userLatLng.second)
        } else {
            emptyFeature
        },
    )
}
