package com.destinationalarm.app.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.destinationalarm.app.domain.model.AppLanguage
import com.destinationalarm.app.domain.model.AppSettings
import com.destinationalarm.app.domain.model.Destination
import com.destinationalarm.app.domain.model.DistanceUnit
import com.destinationalarm.app.domain.model.MapProviderPreference
import com.destinationalarm.app.domain.model.ThemeMode
import com.destinationalarm.app.domain.util.DistanceCalculator
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "destination_alarm_settings")

@Singleton
class SettingsDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val DISTANCE_UNIT = stringPreferencesKey("distance_unit")
        val MAP_PROVIDER = stringPreferencesKey("map_provider")
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_RADIUS_METERS = intPreferencesKey("default_radius_meters")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            distanceUnit = prefs[Keys.DISTANCE_UNIT]
                ?.let { runCatching { DistanceUnit.valueOf(it) }.getOrNull() }
                ?: DistanceUnit.AUTO_METRIC,
            mapProvider = prefs[Keys.MAP_PROVIDER]
                ?.let { runCatching { MapProviderPreference.valueOf(it) }.getOrNull() }
                ?: MapProviderPreference.OPEN_STREET_MAP,
            language = prefs[Keys.LANGUAGE]
                ?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
                ?: AppLanguage.ENGLISH,
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            defaultRadiusMeters = DistanceCalculator.clampRadiusMeters(
                prefs[Keys.DEFAULT_RADIUS_METERS] ?: Destination.DEFAULT_RADIUS_METERS
            )
        )
    }

    suspend fun updateDistanceUnit(unit: DistanceUnit) {
        context.dataStore.edit { it[Keys.DISTANCE_UNIT] = unit.name }
    }

    suspend fun updateMapProvider(provider: MapProviderPreference) {
        context.dataStore.edit { it[Keys.MAP_PROVIDER] = provider.name }
    }

    suspend fun updateDefaultRadius(radiusMeters: Int) {
        context.dataStore.edit {
            it[Keys.DEFAULT_RADIUS_METERS] = DistanceCalculator.clampRadiusMeters(radiusMeters)
        }
    }
}
