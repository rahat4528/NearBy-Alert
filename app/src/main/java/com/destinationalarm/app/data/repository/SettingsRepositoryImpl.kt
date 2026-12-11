package com.destinationalarm.app.data.repository

import com.destinationalarm.app.data.local.preferences.SettingsDataStore
import com.destinationalarm.app.domain.model.AppSettings
import com.destinationalarm.app.domain.model.DistanceUnit
import com.destinationalarm.app.domain.model.MapProviderPreference
import com.destinationalarm.app.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val dataStore: SettingsDataStore
) : SettingsRepository {

    override val settings: Flow<AppSettings> = dataStore.settingsFlow

    override suspend fun updateDistanceUnit(unit: DistanceUnit) {
        dataStore.updateDistanceUnit(unit)
    }

    override suspend fun updateMapProvider(provider: MapProviderPreference) {
        dataStore.updateMapProvider(provider)
    }

    override suspend fun updateDefaultRadius(radiusMeters: Int) {
        dataStore.updateDefaultRadius(radiusMeters)
    }
}
