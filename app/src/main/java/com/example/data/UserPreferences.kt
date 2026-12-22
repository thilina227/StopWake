package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.stopWakeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "stopwake_prefs",
)

data class UserPreferences(
    val useMetricUnits: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val defaultRadiusMeters: Int = 1000,
    val defaultSnoozeMinutes: Int = 5,
    val escalateVolume: Boolean = true,
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val USE_METRIC = booleanPreferencesKey("use_metric_units")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_RADIUS = intPreferencesKey("default_radius_meters")
        val DEFAULT_SNOOZE = intPreferencesKey("default_snooze_minutes")
        val ESCALATE_VOLUME = booleanPreferencesKey("escalate_volume")
    }

    val preferences: Flow<UserPreferences> = context.stopWakeDataStore.data.map { prefs ->
        UserPreferences(
            useMetricUnits = prefs[Keys.USE_METRIC] ?: true,
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name)
            }.getOrDefault(ThemeMode.DARK),
            defaultRadiusMeters = prefs[Keys.DEFAULT_RADIUS] ?: 1000,
            defaultSnoozeMinutes = prefs[Keys.DEFAULT_SNOOZE] ?: 5,
            escalateVolume = prefs[Keys.ESCALATE_VOLUME] ?: true,
        )
    }

    suspend fun setUseMetricUnits(metric: Boolean) {
        context.stopWakeDataStore.edit { it[Keys.USE_METRIC] = metric }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.stopWakeDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDefaultRadiusMeters(radiusMeters: Int) {
        context.stopWakeDataStore.edit { it[Keys.DEFAULT_RADIUS] = radiusMeters }
    }

    suspend fun setDefaultSnoozeMinutes(minutes: Int) {
        context.stopWakeDataStore.edit { it[Keys.DEFAULT_SNOOZE] = minutes }
    }

    suspend fun setEscalateVolume(enabled: Boolean) {
        context.stopWakeDataStore.edit { it[Keys.ESCALATE_VOLUME] = enabled }
    }
}
