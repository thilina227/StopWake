package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.StopAlarm
import com.example.data.UserPreferences
import com.example.geofence.GeoUtils
import com.example.geofence.LiveTripState
import com.example.ui.components.PulsingRadarIndicator
import com.example.ui.components.icon

@Composable
fun TripsScreen(
    alarms: List<StopAlarm>,
    liveTrip: LiveTripState,
    preferences: UserPreferences,
    userLatLng: Pair<Double, Double>?,
    onAddStop: () -> Unit,
    onEditStop: (StopAlarm) -> Unit,
    onToggleAlarm: (StopAlarm, Boolean) -> Unit,
    onDeleteAlarm: (StopAlarm) -> Unit,
    onStopAllTrips: () -> Unit,
    onTestAlarm: () -> Unit,
    onPermissionsUpdated: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var hasLocation by remember { mutableStateOf(GeoUtils.hasAnyLocationPermission(context)) }
    var hasNotification by remember { mutableStateOf(GeoUtils.hasNotificationPermission(context)) }
    var pendingDelete by remember { mutableStateOf<StopAlarm?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        hasLocation = GeoUtils.hasAnyLocationPermission(context)
        hasNotification = GeoUtils.hasNotificationPermission(context)
        onPermissionsUpdated()
    }

    val activeAlarms = remember(alarms) { alarms.filter { it.isActive } }
    val primaryActive = remember(activeAlarms, liveTrip.primaryAlarmId) {
        activeAlarms.find { it.id == liveTrip.primaryAlarmId } ?: activeAlarms.firstOrNull()
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 12.dp,
                bottom = 104.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top Brand Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Radar,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "StopWake",
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = if (activeAlarms.isEmpty()) {
                                    "Geofence wake alarms"
                                } else {
                                    "${activeAlarms.size} stop${if (activeAlarms.size > 1) "s" else ""} actively watched"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (activeAlarms.isEmpty()) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                },
                            )
                        }
                    }

                    IconButton(
                        onClick = onTestAlarm,
                        modifier = Modifier.testTag("header_test_alarm_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = "Preview wake alarm",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // Permission Prompt Banner
            item {
                AnimatedVisibility(
                    visible = !hasLocation || !hasNotification,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    PermissionBannerCard(
                        needsLocation = !hasLocation,
                        needsNotification = !hasNotification,
                        onGrantClick = {
                            val req = buildList {
                                if (!hasLocation) {
                                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                }
                                if (!hasNotification && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    add(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }.toTypedArray()
                            if (req.isNotEmpty()) permissionLauncher.launch(req)
                        },
                    )
                }
            }

            // Live Armed Radar Card
            if (primaryActive != null) {
                item {
                    val distMeters = liveTrip.distanceByAlarmId[primaryActive.id]
                        ?: userLatLng?.let {
                            GeoUtils.haversineMeters(
                                it.first,
                                it.second,
                                primaryActive.latitude,
                                primaryActive.longitude,
                            )
                        }
                    val startDist = liveTrip.initialDistanceByAlarmId[primaryActive.id] ?: distMeters
                    val progress = if (distMeters != null && startDist != null && startDist > primaryActive.radiusMeters) {
                        val rem = (distMeters - primaryActive.radiusMeters).coerceAtLeast(0.0)
                        val tot = (startDist - primaryActive.radiusMeters).coerceAtLeast(1.0)
                        ((tot - rem) / tot).toFloat().coerceIn(0.04f, 1f)
                    } else {
                        0.08f
                    }
                    ActiveTripRadarCard(
                        alarm = primaryActive,
                        distanceMeters = distMeters,
                        speedMps = liveTrip.currentSpeedMps,
                        progress = progress,
                        activeCount = activeAlarms.size,
                        useMetric = preferences.useMetricUnits,
                        onOpenMap = { onEditStop(primaryActive) },
                        onStopAll = onStopAllTrips,
                    )
                }
            }

            // Empty State Hero
            if (alarms.isEmpty()) {
                item {
                    EmptyTripsHeroCard(onAddStop = onAddStop)
                }
            } else {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Saved Stops",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "${alarms.size} total",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                items(alarms, key = { it.id }) { alarm ->
                    val distanceMeters = liveTrip.distanceByAlarmId[alarm.id]
                        ?: userLatLng?.let {
                            GeoUtils.haversineMeters(it.first, it.second, alarm.latitude, alarm.longitude)
                        }
                    StopAlarmCard(
                        alarm = alarm,
                        distanceMeters = distanceMeters,
                        useMetric = preferences.useMetricUnits,
                        onClick = { onEditStop(alarm) },
                        onToggleActive = { checked -> onToggleAlarm(alarm, checked) },
                        onDelete = { pendingDelete = alarm },
                    )
                }
            }
        }

        // Floating Action Button to add new destination stop
        ExtendedFloatingActionButton(
            onClick = onAddStop,
            icon = { Icon(Icons.Filled.AddLocationAlt, contentDescription = null) },
            text = { Text("New Stop", style = MaterialTheme.typography.labelLarge) },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 20.dp)
                .testTag("add_stop_fab"),
        )
    }

    pendingDelete?.let { alarm ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete \"${alarm.name}\"?") },
            text = { Text("This will remove the saved stop and cancel any active geofence for it.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteAlarm(alarm)
                        pendingDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_stop_button"),
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun PermissionBannerCard(
    needsLocation: Boolean,
    needsNotification: Boolean,
    onGrantClick: () -> Unit,
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.LocationOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        needsLocation && needsNotification -> "Enable Location & Alerts"
                        needsLocation -> "Location Access Needed"
                        else -> "Notifications Disabled"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Required so StopWake can monitor geofences and wake you reliably.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onGrantClick,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("grant_permissions_button"),
                ) {
                    Text("Allow Access", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun ActiveTripRadarCard(
    alarm: StopAlarm,
    distanceMeters: Double?,
    speedMps: Float?,
    progress: Float,
    activeCount: Int,
    useMetric: Boolean,
    onOpenMap: () -> Unit,
    onStopAll: () -> Unit,
) {
    val teal = MaterialTheme.colorScheme.secondary
    val amber = MaterialTheme.colorScheme.primary
    val etaText = if (distanceMeters != null) {
        GeoUtils.formatEta(GeoUtils.estimateEtaMinutes(distanceMeters, speedMps, alarm.transitMode))
    } else {
        "Acquiring GPS…"
    }

    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenMap)
            .testTag("active_trip_card"),
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            teal.copy(alpha = 0.16f),
                            MaterialTheme.colorScheme.surfaceContainerHigh,
                        ),
                    ),
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    PulsingRadarIndicator(
                        active = true,
                        centerIcon = alarm.transitMode.icon(),
                        size = 56.dp,
                        ringColor = teal,
                        coreColor = amber,
                        contentDescription = "Active geofence monitoring",
                    )
                    Column {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = teal.copy(alpha = 0.2f),
                        ) {
                            Text(
                                text = if (activeCount > 1) "ARMED · $activeCount STOPS" else "RADAR ARMED",
                                style = MaterialTheme.typography.labelSmall,
                                color = teal,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = alarm.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column {
                    Text(
                        text = distanceMeters?.let { GeoUtils.formatDistance(it, useMetric) } ?: "Locating…",
                        style = MaterialTheme.typography.displayMedium,
                        color = amber,
                    )
                    Text(
                        text = "ETA $etaText · alerts at ${GeoUtils.formatRadiusShort(alarm.radiusMeters, useMetric)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                OutlinedButton(
                    onClick = onStopAll,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.tertiary,
                    ),
                    modifier = Modifier.testTag("stop_trip_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.StopCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Stop", style = MaterialTheme.typography.labelLarge)
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50)),
                color = teal,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
        }
    }
}

@Composable
private fun EmptyTripsHeroCard(onAddStop: () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_transit_hero),
                    contentDescription = stringResource(R.string.cd_hero_banner),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.96f),
                                ),
                            ),
                        ),
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MyLocation,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Train · Bus · Road Trip",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Rest easy. Never miss your stop.",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Pin any station, rest area, or city on the map. Choose a wake-up radius, custom alarm tone, and vibration pattern — StopWake alerts you right as you approach.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = onAddStop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("empty_add_stop_button"),
                    shape = MaterialTheme.shapes.large,
                ) {
                    Icon(Icons.Filled.AddLocationAlt, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Set Your First Destination", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun StopAlarmCard(
    alarm: StopAlarm,
    distanceMeters: Double?,
    useMetric: Boolean,
    onClick: () -> Unit,
    onToggleActive: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val accent = if (alarm.isActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (alarm.isActive) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("stop_card_${alarm.id}"),
    ) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = accent.copy(alpha = 0.16f),
                    modifier = Modifier.size(46.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = alarm.transitMode.icon(),
                            contentDescription = alarm.transitMode.label,
                            tint = accent,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = alarm.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = alarm.address.ifBlank {
                            GeoUtils.formatCoordinates(alarm.latitude, alarm.longitude)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Switch(
                    checked = alarm.isActive,
                    onCheckedChange = onToggleActive,
                    modifier = Modifier.testTag("stop_switch_${alarm.id}"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    InfoPill(
                        text = GeoUtils.formatRadiusShort(alarm.radiusMeters, useMetric),
                        tint = accent,
                    )
                    InfoPill(
                        text = alarm.alertSoundType.label,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        leadingIcon = Icons.Filled.Vibration,
                    )
                    if (distanceMeters != null) {
                        Text(
                            text = "${GeoUtils.formatDistance(distanceMeters, useMetric)} away",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("stop_delete_${alarm.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete ${alarm.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoPill(
    text: String,
    tint: Color,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = tint.copy(alpha = 0.12f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(12.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
            )
        }
    }
}
