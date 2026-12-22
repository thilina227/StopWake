package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AlertSoundType
import com.example.data.StopAlarm
import com.example.data.ThemeMode
import com.example.data.TransitMode
import com.example.data.UserPreferences
import com.example.data.VibrationPattern
import com.example.geofence.GeoUtils
import com.example.ui.components.OpenMapPicker
import com.example.ui.components.icon
import com.example.ui.viewmodel.PlaceResult
import kotlin.math.roundToInt

private val RADIUS_PRESETS = listOf(500, 1000, 2000, 5000)
private val SNOOZE_PRESETS = listOf(2, 5, 10)

@Composable
fun MapPickerScreen(
    existingAlarm: StopAlarm?,
    preferences: UserPreferences,
    userLatLng: Pair<Double, Double>?,
    searchResults: List<PlaceResult>,
    isSearching: Boolean,
    searchError: String?,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onFetchLocation: () -> Unit,
    onPreviewSound: (AlertSoundType, Int) -> Unit,
    onPreviewVibration: (VibrationPattern) -> Unit,
    onSave: (StopAlarm, Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }
    val context = LocalContext.current

    val darkMap = when (preferences.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    var searchQuery by remember { mutableStateOf("") }
    var stopName by remember(existingAlarm) { mutableStateOf(existingAlarm?.name.orEmpty()) }
    var address by remember(existingAlarm) { mutableStateOf(existingAlarm?.address.orEmpty()) }
    var selectedLat by remember(existingAlarm) {
        mutableStateOf(existingAlarm?.latitude ?: userLatLng?.first ?: 40.7527)
    }
    var selectedLon by remember(existingAlarm) {
        mutableStateOf(existingAlarm?.longitude ?: userLatLng?.second ?: -73.9772)
    }
    var radiusMeters by remember(existingAlarm) {
        mutableFloatStateOf((existingAlarm?.radiusMeters ?: preferences.defaultRadiusMeters).toFloat())
    }
    var transitMode by remember(existingAlarm) {
        mutableStateOf(existingAlarm?.transitMode ?: TransitMode.TRAIN)
    }
    var soundType by remember(existingAlarm) {
        mutableStateOf(existingAlarm?.alertSoundType ?: AlertSoundType.ALARM_URGENT)
    }
    var vibrationPattern by remember(existingAlarm) {
        mutableStateOf(existingAlarm?.vibrationPattern ?: VibrationPattern.RAPID_PULSE)
    }
    var enablePreAlert by remember(existingAlarm) {
        mutableStateOf(existingAlarm?.enablePreAlert ?: true)
    }
    var customMessage by remember(existingAlarm) {
        mutableStateOf(
            existingAlarm?.customMessage
                ?: "Approaching your stop — wake up and gather your bags!",
        )
    }
    var ringVolume by remember(existingAlarm) {
        mutableFloatStateOf((existingAlarm?.ringVolumePercent ?: 90).toFloat())
    }
    var snoozeMinutes by remember(existingAlarm) {
        mutableIntStateOf(existingAlarm?.snoozeMinutes ?: preferences.defaultSnoozeMinutes)
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        onFetchLocation()
    }

    LaunchedEffect(userLatLng) {
        if (existingAlarm == null && userLatLng != null && address.isBlank()) {
            selectedLat = userLatLng.first
            selectedLon = userLatLng.second
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Top Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("map_back_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = if (existingAlarm == null) "New Wake Stop" else "Edit Wake Stop",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.padding(end = 8.dp),
                ) {
                    Text(
                        text = GeoUtils.formatRadiusShort(radiusMeters.roundToInt(), preferences.useMetricUnits),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            }
        }

        // Interactive OpenStreetMap (MapLibre + OpenFreeMap) Area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.42f),
        ) {
            OpenMapPicker(
                selectedLat = selectedLat,
                selectedLon = selectedLon,
                userLatLng = userLatLng,
                radiusMeters = radiusMeters.roundToInt(),
                enablePreAlert = enablePreAlert,
                darkMap = darkMap,
                onLocationPicked = { lat, lon ->
                    selectedLat = lat
                    selectedLon = lon
                },
            )

            // Floating Search Bar
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    tonalElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = {
                            searchQuery = it
                            onSearchQueryChange(it)
                        },
                        placeholder = { Text("Search station, city, or address…") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            when {
                                isSearching -> CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                )
                                searchQuery.isNotEmpty() -> IconButton(
                                    onClick = {
                                        searchQuery = ""
                                        onClearSearch()
                                    },
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("place_search_input"),
                    )
                }

                AnimatedVisibility(visible = searchResults.isNotEmpty() || searchError != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                    ) {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            searchResults.forEachIndexed { idx, place ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedLat = place.latitude
                                            selectedLon = place.longitude
                                            if (stopName.isBlank()) stopName = place.name
                                            address = place.address
                                            searchQuery = ""
                                            onClearSearch()
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LocationOn,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = place.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = place.address,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (idx < searchResults.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                            if (searchError != null && searchResults.isEmpty()) {
                                Text(
                                    text = searchError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Recenter / Current Location button
            SmallFloatingActionButton(
                onClick = {
                    if (GeoUtils.hasAnyLocationPermission(context)) {
                        onFetchLocation()
                        userLatLng?.let {
                            selectedLat = it.first
                            selectedLon = it.second
                        }
                    } else {
                        val perms = buildList {
                            add(Manifest.permission.ACCESS_FINE_LOCATION)
                            add(Manifest.permission.ACCESS_COARSE_LOCATION)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                add(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }.toTypedArray()
                        permLauncher.launch(perms)
                    }
                },
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.secondary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
                    .testTag("recenter_location_button"),
            ) {
                Icon(Icons.Filled.MyLocation, contentDescription = "Use my current location")
            }
        }

        // Scrollable Stop & Custom Notification Configuration Panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.58f)
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Stop Name
            OutlinedTextField(
                value = stopName,
                onValueChange = { stopName = it },
                label = { Text("Destination Stop Name") },
                placeholder = { Text("e.g., Central Station, Exit 14") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stop_name_input"),
            )

            // Transit Mode Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Trip Mode",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TransitMode.entries.forEach { mode ->
                        FilterChip(
                            selected = transitMode == mode,
                            onClick = { transitMode = mode },
                            label = { Text(mode.label) },
                            leadingIcon = {
                                Icon(
                                    imageVector = mode.icon(),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            modifier = Modifier.testTag("mode_chip_${mode.name.lowercase()}"),
                        )
                    }
                }
            }

            // Geofence Radius Card
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Geofence Wake Radius", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = GeoUtils.formatRadiusShort(radiusMeters.roundToInt(), preferences.useMetricUnits),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Slider(
                        value = radiusMeters,
                        onValueChange = { radiusMeters = (it / 100f).roundToInt() * 100f },
                        valueRange = 300f..10000f,
                        modifier = Modifier.testTag("radius_slider"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RADIUS_PRESETS.forEach { preset ->
                            FilterChip(
                                selected = radiusMeters.roundToInt() == preset,
                                onClick = { radiusMeters = preset.toFloat() },
                                label = {
                                    Text(GeoUtils.formatRadiusShort(preset, preferences.useMetricUnits))
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pre-arrival heads-up alert",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "Gentle notification at ${GeoUtils.formatRadiusShort((radiusMeters * 2).roundToInt(), preferences.useMetricUnits)} before full alarm",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = enablePreAlert,
                            onCheckedChange = { enablePreAlert = it },
                            modifier = Modifier.testTag("pre_alert_switch"),
                        )
                    }
                }
            }

            // Custom Notification & Wake Alert Card
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text("Custom Notification", style = MaterialTheme.typography.titleSmall)
                    }

                    // Sound Tone
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Alert Sound", style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = soundType.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AlertSoundType.entries.forEach { sound ->
                            FilterChip(
                                selected = soundType == sound,
                                onClick = {
                                    soundType = sound
                                    onPreviewSound(sound, ringVolume.roundToInt())
                                },
                                label = { Text(sound.label) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = sound.icon(),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                            )
                        }
                    }

                    // Ring Volume
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Volume", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = ringVolume,
                            onValueChange = { ringVolume = it },
                            valueRange = 20f..100f,
                            enabled = soundType != AlertSoundType.SILENT_VIBRATE,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { onPreviewSound(soundType, ringVolume.roundToInt()) },
                            enabled = soundType != AlertSoundType.SILENT_VIBRATE,
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Preview alert tone")
                        }
                    }

                    // Vibration Pattern
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Vibration,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text("Vibration Pattern", style = MaterialTheme.typography.labelMedium)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        VibrationPattern.entries.forEach { pattern ->
                            FilterChip(
                                selected = vibrationPattern == pattern,
                                onClick = {
                                    vibrationPattern = pattern
                                    onPreviewVibration(pattern)
                                },
                                label = { Text(pattern.label) },
                            )
                        }
                    }

                    // Snooze chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Snooze", style = MaterialTheme.typography.labelMedium)
                        SNOOZE_PRESETS.forEach { min ->
                            FilterChip(
                                selected = snoozeMinutes == min,
                                onClick = { snoozeMinutes = min },
                                label = { Text("$min min") },
                            )
                        }
                    }

                    // Custom Wake Message
                    OutlinedTextField(
                        value = customMessage,
                        onValueChange = { customMessage = it },
                        label = { Text("Wake-up Note") },
                        placeholder = { Text("e.g., Grab your bag, exit on the right") },
                        maxLines = 2,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_message_input"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(64.dp))
        }

        // Sticky Bottom Save Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val buildAlarm: () -> StopAlarm = {
                    StopAlarm(
                        id = existingAlarm?.id ?: 0L,
                        name = stopName.trim().ifBlank { "My Stop" },
                        address = address.trim(),
                        latitude = selectedLat,
                        longitude = selectedLon,
                        radiusMeters = radiusMeters.roundToInt(),
                        transitMode = transitMode,
                        alertSoundType = soundType,
                        vibrationPattern = vibrationPattern,
                        customMessage = customMessage.trim().ifBlank {
                            "Approaching your stop — wake up!"
                        },
                        enablePreAlert = enablePreAlert,
                        ringVolumePercent = ringVolume.roundToInt(),
                        snoozeMinutes = snoozeMinutes,
                        createdAt = existingAlarm?.createdAt ?: System.currentTimeMillis(),
                    )
                }
                OutlinedButton(
                    onClick = { onSave(buildAlarm(), false) },
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                    modifier = Modifier.testTag("save_only_button"),
                ) {
                    Text("Save", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = { onSave(buildAlarm(), true) },
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_and_arm_button"),
                ) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f)) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier
                                .padding(3.dp)
                                .size(16.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save & Arm Alarm", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
