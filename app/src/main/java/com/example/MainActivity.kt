package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.StopAlarm
import com.example.data.ThemeMode
import com.example.ui.screens.MapPickerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TripsScreen
import com.example.ui.theme.StopWakeTheme
import com.example.ui.viewmodel.MainViewModel

private const val ROUTE_TRIPS = "trips"
private const val ROUTE_MAP_BASE = "map_picker"
private const val ROUTE_MAP_ARG = "map_picker?alarmId={alarmId}"
private const val ROUTE_SETTINGS = "settings"

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val NAV_ITEMS = listOf(
    NavDestination(
        route = ROUTE_TRIPS,
        label = "Trips",
        selectedIcon = Icons.Filled.Radar,
        unselectedIcon = Icons.Outlined.Radar,
        testTag = "nav_trips",
    ),
    NavDestination(
        route = ROUTE_MAP_BASE,
        label = "Map Pin",
        selectedIcon = Icons.Filled.AddLocationAlt,
        unselectedIcon = Icons.Outlined.AddLocationAlt,
        testTag = "nav_map",
    ),
    NavDestination(
        route = ROUTE_SETTINGS,
        label = "Settings",
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings",
    ),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StopWakeRoot()
        }
    }
}

@Composable
private fun StopWakeRoot(viewModel: MainViewModel = viewModel()) {
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val alarms by viewModel.alarms.collectAsStateWithLifecycle()
    val liveTrip by viewModel.liveTrip.collectAsStateWithLifecycle()
    val userLatLng by viewModel.userLatLng.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
    val searchError by viewModel.searchError.collectAsStateWithLifecycle()

    val darkTheme = when (preferences.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_TRIPS
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    StopWakeTheme(darkTheme = darkTheme) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail && !currentRoute.startsWith(ROUTE_MAP_BASE)) {
                        NavigationBar {
                            NAV_ITEMS.forEach { dest ->
                                val selected = if (dest.route == ROUTE_MAP_BASE) {
                                    currentRoute.startsWith(ROUTE_MAP_BASE)
                                } else {
                                    currentRoute == dest.route
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(dest.route) {
                                            popUpTo(ROUTE_TRIPS) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag(dest.testTag),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useRail) {
                        NavigationRail {
                            NAV_ITEMS.forEach { dest ->
                                val selected = if (dest.route == ROUTE_MAP_BASE) {
                                    currentRoute.startsWith(ROUTE_MAP_BASE)
                                } else {
                                    currentRoute == dest.route
                                }
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(dest.route) {
                                            popUpTo(ROUTE_TRIPS) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag(dest.testTag),
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_TRIPS,
                        modifier = Modifier.weight(1f),
                    ) {
                        composable(ROUTE_TRIPS) {
                            TripsScreen(
                                alarms = alarms,
                                liveTrip = liveTrip,
                                preferences = preferences,
                                userLatLng = userLatLng,
                                onAddStop = { navController.navigate(ROUTE_MAP_BASE) },
                                onEditStop = { alarm ->
                                    navController.navigate("$ROUTE_MAP_BASE?alarmId=${alarm.id}")
                                },
                                onToggleAlarm = viewModel::toggleAlarmActive,
                                onDeleteAlarm = viewModel::deleteAlarm,
                                onStopAllTrips = viewModel::stopAllActiveTrips,
                                onTestAlarm = { viewModel.triggerTestAlarm(alarms.firstOrNull()) },
                                onPermissionsUpdated = viewModel::fetchLastKnownLocation,
                            )
                        }

                        composable(
                            route = ROUTE_MAP_ARG,
                            arguments = listOf(
                                navArgument("alarmId") {
                                    type = NavType.LongType
                                    defaultValue = -1L
                                },
                            ),
                        ) { entry ->
                            val alarmId = entry.arguments?.getLong("alarmId") ?: -1L
                            var loadedAlarm by remember(alarmId) {
                                mutableStateOf<StopAlarm?>(alarms.find { it.id == alarmId })
                            }
                            LaunchedEffect(alarmId) {
                                if (alarmId > 0L) {
                                    loadedAlarm = viewModel.getAlarmById(alarmId)
                                }
                            }
                            MapPickerScreen(
                                existingAlarm = loadedAlarm,
                                preferences = preferences,
                                userLatLng = userLatLng,
                                searchResults = searchResults,
                                isSearching = isSearching,
                                searchError = searchError,
                                onSearchQueryChange = viewModel::searchPlaces,
                                onClearSearch = viewModel::clearSearch,
                                onFetchLocation = viewModel::fetchLastKnownLocation,
                                onPreviewSound = viewModel::previewSound,
                                onPreviewVibration = viewModel::previewVibration,
                                onSave = { alarm, armNow ->
                                    viewModel.saveAlarm(alarm, armNow) {
                                        navController.popBackStack()
                                    }
                                },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(ROUTE_SETTINGS) {
                            SettingsScreen(
                                preferences = preferences,
                                onSetMetric = viewModel::setUseMetricUnits,
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetDefaultRadius = viewModel::setDefaultRadiusMeters,
                                onSetDefaultSnooze = viewModel::setDefaultSnoozeMinutes,
                                onSetEscalateVolume = viewModel::setEscalateVolume,
                                onTestAlarm = { viewModel.triggerTestAlarm(alarms.firstOrNull()) },
                            )
                        }
                    }
                }
            }
        }
    }
}
