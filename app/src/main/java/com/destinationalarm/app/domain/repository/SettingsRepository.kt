package com.destinationalarm.app.domain.repository

import com.destinationalarm.app.domain.model.AppLanguage
import com.destinationalarm.app.domain.model.AppSettings
import com.destinationalarm.app.domain.model.DistanceUnit
import com.destinationalarm.app.domain.model.MapProviderPreference
import com.destinationalarm.app.domain.model.ThemeMode
import com.destinationalarm.app.domain.model.VibrationPattern
import com.destinationalarm.app.domain.voice.VoiceAnnouncementScheduler
import com.destinationalarm.app.domain.voice.VoiceLanguage
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<AppSettings>

    suspend fun updateDistanceUnit(unit: DistanceUnit)

    suspend fun updateMapProvider(provider: MapProviderPreference)

    suspend fun updateDefaultRadius(radiusMeters: Int)

    suspend fun updateLanguage(language: AppLanguage)

    suspend fun updateThemeMode(themeMode: ThemeMode)

    suspend fun updateAlarmTone(
        uri: String?,
        title: String,
    )

    suspend fun updateVibrationPattern(pattern: VibrationPattern)

    suspend fun updateAlarmVolumePercent(percent: Int)

    suspend fun updateGradualVolume(enabled: Boolean)

    suspend fun updatePreWarningEnabled(enabled: Boolean)

    suspend fun setOnboardingCompleted(completed: Boolean)

    suspend fun updateTripRecorderEnabled(enabled: Boolean)

    suspend fun updateCommunityStopsEnabled(enabled: Boolean)

    suspend fun updateCommunityContributionCount(count: Int)

    suspend fun incrementCommunityContributionCount()

    suspend fun updateVoiceEnabled(enabled: Boolean)

    suspend fun updateVoiceLanguage(language: VoiceLanguage)

    suspend fun updateVoiceSpeechRate(rate: Float)

    suspend fun updateVoiceThresholds(thresholdsMeters: List<Int>)

    suspend fun getVoiceSchedulerState(destinationId: Long): VoiceAnnouncementScheduler.SchedulerState

    suspend fun saveVoiceSchedulerState(state: VoiceAnnouncementScheduler.SchedulerState)

    suspend fun updateWearWatchAlertEnabled(enabled: Boolean)
}
