package com.destinationalarm.app.data.repository

import com.destinationalarm.app.data.local.preferences.SettingsDataStore
import com.destinationalarm.app.domain.model.AppLanguage
import com.destinationalarm.app.domain.model.AppSettings
import com.destinationalarm.app.domain.model.DistanceUnit
import com.destinationalarm.app.domain.model.MapProviderPreference
import com.destinationalarm.app.domain.model.ThemeMode
import com.destinationalarm.app.domain.model.VibrationPattern
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.domain.voice.VoiceAnnouncementScheduler
import com.destinationalarm.app.domain.voice.VoiceLanguage
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepositoryImpl
    @Inject
    constructor(
        private val dataStore: SettingsDataStore,
    ) : SettingsRepository {
        override val settings: Flow<AppSettings> = dataStore.settingsFlow

        override suspend fun updateDistanceUnit(unit: DistanceUnit) = dataStore.updateDistanceUnit(unit)

        override suspend fun updateMapProvider(provider: MapProviderPreference) = dataStore.updateMapProvider(provider)

        override suspend fun updateDefaultRadius(radiusMeters: Int) = dataStore.updateDefaultRadius(radiusMeters)

        override suspend fun updateLanguage(language: AppLanguage) = dataStore.updateLanguage(language)

        override suspend fun updateThemeMode(themeMode: ThemeMode) = dataStore.updateThemeMode(themeMode)

        override suspend fun updateAlarmTone(
            uri: String?,
            title: String,
        ) = dataStore.updateAlarmTone(uri, title)

        override suspend fun updateVibrationPattern(pattern: VibrationPattern) =
            dataStore.updateVibrationPattern(
                pattern,
            )

        override suspend fun updateAlarmVolumePercent(percent: Int) = dataStore.updateAlarmVolumePercent(percent)

        override suspend fun updateGradualVolume(enabled: Boolean) = dataStore.updateGradualVolume(enabled)

        override suspend fun updatePreWarningEnabled(enabled: Boolean) = dataStore.updatePreWarningEnabled(enabled)

        override suspend fun setOnboardingCompleted(completed: Boolean) = dataStore.setOnboardingCompleted(completed)

        override suspend fun updateTripRecorderEnabled(enabled: Boolean) = dataStore.updateTripRecorderEnabled(enabled)

        override suspend fun updateCommunityStopsEnabled(enabled: Boolean) =
            dataStore.updateCommunityStopsEnabled(enabled)

        override suspend fun updateCommunityContributionCount(count: Int) =
            dataStore.updateCommunityContributionCount(count)

        override suspend fun incrementCommunityContributionCount() = dataStore.incrementCommunityContributionCount()

        override suspend fun updateVoiceEnabled(enabled: Boolean) = dataStore.updateVoiceEnabled(enabled)

        override suspend fun updateVoiceLanguage(language: VoiceLanguage) = dataStore.updateVoiceLanguage(language)

        override suspend fun updateVoiceSpeechRate(rate: Float) = dataStore.updateVoiceSpeechRate(rate)

        override suspend fun updateVoiceThresholds(thresholdsMeters: List<Int>) =
            dataStore.updateVoiceThresholds(thresholdsMeters)

        override suspend fun getVoiceSchedulerState(destinationId: Long) =
            dataStore.getVoiceSchedulerState(destinationId)

        override suspend fun saveVoiceSchedulerState(state: VoiceAnnouncementScheduler.SchedulerState) =
            dataStore.saveVoiceSchedulerState(state)

        override suspend fun updateWearWatchAlertEnabled(enabled: Boolean) =
            dataStore.updateWearWatchAlertEnabled(enabled)
    }
