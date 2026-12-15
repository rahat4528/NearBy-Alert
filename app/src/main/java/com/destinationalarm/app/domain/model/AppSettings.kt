package com.destinationalarm.app.domain.model

import com.destinationalarm.app.domain.voice.VoiceAnnouncementScheduler
import com.destinationalarm.app.domain.voice.VoiceLanguage

enum class DistanceUnit {
    AUTO_METRIC,
    METERS_ONLY,
    KILOMETERS_ONLY,
}

enum class MapProviderPreference {
    AUTO,
    GOOGLE_MAPS,
    OPEN_STREET_MAP,
}

enum class AppLanguage {
    ENGLISH,
    BANGLA,
}

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT,
}

enum class VibrationPattern {
    STRONG_PULSE,
    CONTINUOUS,
    GENTLE,
    OFF,
}

data class AppSettings(
    val distanceUnit: DistanceUnit = DistanceUnit.AUTO_METRIC,
    val mapProvider: MapProviderPreference = MapProviderPreference.OPEN_STREET_MAP,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultRadiusMeters: Int = Destination.DEFAULT_RADIUS_METERS,
    val alarmToneUri: String? = null,
    val alarmToneTitle: String = "Default Alarm",
    val vibrationPattern: VibrationPattern = VibrationPattern.STRONG_PULSE,
    val alarmVolumePercent: Int = 90,
    val gradualVolumeIncrease: Boolean = true,
    val preWarningEnabled: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val tripRecorderEnabled: Boolean = false,
    val communityStopsEnabled: Boolean = true,
    val communityContributionCount: Int = 0,
    val voiceEnabled: Boolean = true,
    val voiceLanguage: VoiceLanguage = VoiceLanguage.BANGLA,
    val voiceSpeechRate: Float = 0.95f,
    val voiceThresholdsMeters: List<Int> = VoiceAnnouncementScheduler.DEFAULT_THRESHOLDS_METERS,
    val wearWatchAlertEnabled: Boolean = true,
)
