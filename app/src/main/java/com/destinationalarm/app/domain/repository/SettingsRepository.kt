package com.destinationalarm.app.domain.repository

import com.destinationalarm.app.domain.model.AppSettings
import com.destinationalarm.app.domain.model.DistanceUnit
import com.destinationalarm.app.domain.model.MapProviderPreference
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun updateDistanceUnit(unit: DistanceUnit)
    suspend fun updateMapProvider(provider: MapProviderPreference)
    suspend fun updateDefaultRadius(radiusMeters: Int)
}
