package com.destinationalarm.app.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.destinationalarm.app.domain.model.AppLanguage
import com.destinationalarm.app.domain.model.AppSettings
import com.destinationalarm.app.domain.model.Destination
import com.destinationalarm.app.domain.model.DistanceUnit
import com.destinationalarm.app.domain.model.MapProviderPreference
import com.destinationalarm.app.domain.model.ThemeMode
import com.destinationalarm.app.domain.model.VibrationPattern
import com.destinationalarm.app.domain.util.DistanceCalculator
import com.destinationalarm.app.domain.voice.VoiceAnnouncementScheduler
import com.destinationalarm.app.domain.voice.VoiceLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "destination_alarm_settings")

@Singleton
class SettingsDataStore
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        private object Keys {
            val DISTANCE_UNIT = stringPreferencesKey("distance_unit")
            val MAP_PROVIDER = stringPreferencesKey("map_provider")
            val LANGUAGE = stringPreferencesKey("language")
            val THEME_MODE = stringPreferencesKey("theme_mode")
            val DEFAULT_RADIUS_METERS = intPreferencesKey("default_radius_meters")
            val ALARM_TONE_URI = stringPreferencesKey("alarm_tone_uri")
            val ALARM_TONE_TITLE = stringPreferencesKey("alarm_tone_title")
            val VIBRATION_PATTERN = stringPreferencesKey("vibration_pattern")
            val ALARM_VOLUME_PERCENT = intPreferencesKey("alarm_volume_percent")
            val GRADUAL_VOLUME = booleanPreferencesKey("gradual_volume")
            val PRE_WARNING_ENABLED = booleanPreferencesKey("pre_warning_enabled")
            val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
            val TRIP_RECORDER_ENABLED = booleanPreferencesKey("trip_recorder_enabled")
            val COMMUNITY_STOPS_ENABLED = booleanPreferencesKey("community_stops_enabled")
            val COMMUNITY_CONTRIBUTION_COUNT = intPreferencesKey("community_contribution_count")
            val VOICE_ENABLED = booleanPreferencesKey("voice_enabled")
            val VOICE_LANGUAGE = stringPreferencesKey("voice_language")
            val VOICE_SPEECH_RATE = floatPreferencesKey("voice_speech_rate")
            val VOICE_THRESHOLDS_CSV = stringPreferencesKey("voice_thresholds_csv")
            val VOICE_STATE_DEST_ID = longPreferencesKey("voice_state_dest_id")
            val VOICE_STATE_SPOKEN_CSV = stringPreferencesKey("voice_state_spoken_csv")
            val VOICE_STATE_FINAL_SPOKEN = booleanPreferencesKey("voice_state_final_spoken")
            val WEAR_WATCH_ALERT_ENABLED = booleanPreferencesKey("wear_watch_alert_enabled")
        }

        val settingsFlow: Flow<AppSettings> =
            context.dataStore.data.map { prefs ->
                AppSettings(
                    distanceUnit =
                        prefs[Keys.DISTANCE_UNIT]
                            ?.let { runCatching { DistanceUnit.valueOf(it) }.getOrNull() }
                            ?: DistanceUnit.AUTO_METRIC,
                    mapProvider =
                        prefs[Keys.MAP_PROVIDER]
                            ?.let { runCatching { MapProviderPreference.valueOf(it) }.getOrNull() }
                            ?: MapProviderPreference.OPEN_STREET_MAP,
                    language =
                        prefs[Keys.LANGUAGE]
                            ?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
                            ?: AppLanguage.ENGLISH,
                    themeMode =
                        prefs[Keys.THEME_MODE]
                            ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                            ?: ThemeMode.SYSTEM,
                    defaultRadiusMeters =
                        DistanceCalculator.clampRadiusMeters(
                            prefs[Keys.DEFAULT_RADIUS_METERS] ?: Destination.DEFAULT_RADIUS_METERS,
                        ),
                    alarmToneUri = prefs[Keys.ALARM_TONE_URI]?.takeIf { it.isNotBlank() },
                    alarmToneTitle = prefs[Keys.ALARM_TONE_TITLE] ?: "Default Alarm",
                    vibrationPattern =
                        prefs[Keys.VIBRATION_PATTERN]
                            ?.let { runCatching { VibrationPattern.valueOf(it) }.getOrNull() }
                            ?: VibrationPattern.STRONG_PULSE,
                    alarmVolumePercent = (prefs[Keys.ALARM_VOLUME_PERCENT] ?: 90).coerceIn(20, 100),
                    gradualVolumeIncrease = prefs[Keys.GRADUAL_VOLUME] ?: true,
                    preWarningEnabled = prefs[Keys.PRE_WARNING_ENABLED] ?: true,
                    onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                    tripRecorderEnabled = prefs[Keys.TRIP_RECORDER_ENABLED] ?: false,
                    communityStopsEnabled = prefs[Keys.COMMUNITY_STOPS_ENABLED] ?: true,
                    communityContributionCount = (prefs[Keys.COMMUNITY_CONTRIBUTION_COUNT] ?: 0).coerceAtLeast(0),
                    voiceEnabled = prefs[Keys.VOICE_ENABLED] ?: true,
                    voiceLanguage =
                        prefs[Keys.VOICE_LANGUAGE]
                            ?.let { runCatching { VoiceLanguage.valueOf(it) }.getOrNull() }
                            ?: VoiceLanguage.BANGLA,
                    voiceSpeechRate = (prefs[Keys.VOICE_SPEECH_RATE] ?: 0.95f).coerceIn(0.6f, 1.5f),
                    voiceThresholdsMeters =
                        VoiceAnnouncementScheduler.parseThresholds(prefs[Keys.VOICE_THRESHOLDS_CSV]),
                    wearWatchAlertEnabled = prefs[Keys.WEAR_WATCH_ALERT_ENABLED] ?: true,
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

        suspend fun updateLanguage(language: AppLanguage) {
            context.dataStore.edit { it[Keys.LANGUAGE] = language.name }
        }

        suspend fun updateThemeMode(themeMode: ThemeMode) {
            context.dataStore.edit { it[Keys.THEME_MODE] = themeMode.name }
        }

        suspend fun updateAlarmTone(
            uri: String?,
            title: String,
        ) {
            context.dataStore.edit {
                if (uri.isNullOrBlank()) {
                    it.remove(Keys.ALARM_TONE_URI)
                } else {
                    it[Keys.ALARM_TONE_URI] = uri
                }
                it[Keys.ALARM_TONE_TITLE] = title.ifBlank { "Default Alarm" }
            }
        }

        suspend fun updateVibrationPattern(pattern: VibrationPattern) {
            context.dataStore.edit { it[Keys.VIBRATION_PATTERN] = pattern.name }
        }

        suspend fun updateAlarmVolumePercent(percent: Int) {
            context.dataStore.edit { it[Keys.ALARM_VOLUME_PERCENT] = percent.coerceIn(20, 100) }
        }

        suspend fun updateGradualVolume(enabled: Boolean) {
            context.dataStore.edit { it[Keys.GRADUAL_VOLUME] = enabled }
        }

        suspend fun updatePreWarningEnabled(enabled: Boolean) {
            context.dataStore.edit { it[Keys.PRE_WARNING_ENABLED] = enabled }
        }

        suspend fun setOnboardingCompleted(completed: Boolean) {
            context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
        }

        suspend fun updateTripRecorderEnabled(enabled: Boolean) {
            context.dataStore.edit { it[Keys.TRIP_RECORDER_ENABLED] = enabled }
        }

        suspend fun updateCommunityStopsEnabled(enabled: Boolean) {
            context.dataStore.edit { it[Keys.COMMUNITY_STOPS_ENABLED] = enabled }
        }

        suspend fun updateCommunityContributionCount(count: Int) {
            context.dataStore.edit { it[Keys.COMMUNITY_CONTRIBUTION_COUNT] = count.coerceAtLeast(0) }
        }

        suspend fun incrementCommunityContributionCount() {
            context.dataStore.edit { prefs ->
                val current = prefs[Keys.COMMUNITY_CONTRIBUTION_COUNT] ?: 0
                prefs[Keys.COMMUNITY_CONTRIBUTION_COUNT] = current + 1
            }
        }

        suspend fun updateVoiceEnabled(enabled: Boolean) {
            context.dataStore.edit { it[Keys.VOICE_ENABLED] = enabled }
        }

        suspend fun updateVoiceLanguage(language: VoiceLanguage) {
            context.dataStore.edit { it[Keys.VOICE_LANGUAGE] = language.name }
        }

        suspend fun updateVoiceSpeechRate(rate: Float) {
            context.dataStore.edit { it[Keys.VOICE_SPEECH_RATE] = rate.coerceIn(0.6f, 1.5f) }
        }

        suspend fun updateVoiceThresholds(thresholdsMeters: List<Int>) {
            context.dataStore.edit {
                it[Keys.VOICE_THRESHOLDS_CSV] =
                    VoiceAnnouncementScheduler.serializeThresholds(thresholdsMeters)
            }
        }

        suspend fun getVoiceSchedulerState(destinationId: Long): VoiceAnnouncementScheduler.SchedulerState {
            val prefs = context.dataStore.data.first()
            val storedDest = prefs[Keys.VOICE_STATE_DEST_ID] ?: -1L
            if (storedDest != destinationId) {
                return VoiceAnnouncementScheduler.SchedulerState(destinationId = destinationId)
            }
            val spoken =
                VoiceAnnouncementScheduler.parseThresholds(prefs[Keys.VOICE_STATE_SPOKEN_CSV]).toSet()
            val finalAnnounced = prefs[Keys.VOICE_STATE_FINAL_SPOKEN] ?: false
            return VoiceAnnouncementScheduler.SchedulerState(
                destinationId = destinationId,
                spokenThresholds = spoken,
                finalArrivalAnnounced = finalAnnounced,
            )
        }

        suspend fun saveVoiceSchedulerState(state: VoiceAnnouncementScheduler.SchedulerState) {
            context.dataStore.edit { prefs ->
                prefs[Keys.VOICE_STATE_DEST_ID] = state.destinationId
                prefs[Keys.VOICE_STATE_SPOKEN_CSV] =
                    VoiceAnnouncementScheduler.serializeThresholds(state.spokenThresholds.toList())
                prefs[Keys.VOICE_STATE_FINAL_SPOKEN] = state.finalArrivalAnnounced
            }
        }

        suspend fun updateWearWatchAlertEnabled(enabled: Boolean) {
            context.dataStore.edit { it[Keys.WEAR_WATCH_ALERT_ENABLED] = enabled }
        }
    }
