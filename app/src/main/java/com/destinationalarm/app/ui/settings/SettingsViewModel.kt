package com.destinationalarm.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.destinationalarm.app.BuildConfig
import com.destinationalarm.app.domain.model.AppLanguage
import com.destinationalarm.app.domain.model.AppSettings
import com.destinationalarm.app.domain.model.DistanceUnit
import com.destinationalarm.app.domain.model.GeoPoint
import com.destinationalarm.app.domain.model.MapProviderPreference
import com.destinationalarm.app.domain.model.ThemeMode
import com.destinationalarm.app.domain.model.VibrationPattern
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.domain.repository.StopRepository
import com.destinationalarm.app.service.CommunityStopSyncScheduler
import com.destinationalarm.app.service.ProductionAlarmDispatcher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val hasGoogleMapsKey: Boolean = BuildConfig.ENABLE_GOOGLE_MAPS && BuildConfig.MAPS_API_KEY.isNotBlank(),
    val isSyncingCommunityStops: Boolean = false,
    val lastSyncUpdatedCount: Int? = null,
    val lastSyncUploadedCount: Int? = null,
    val lastSyncWasOnline: Boolean? = null,
)

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val settingsRepository: SettingsRepository,
        private val alarmDispatcher: ProductionAlarmDispatcher,
        private val stopRepository: StopRepository,
        private val communitySyncScheduler: CommunityStopSyncScheduler,
    ) : ViewModel() {
        private val isSyncing = MutableStateFlow(false)
        private val syncSummary = MutableStateFlow<Triple<Boolean, Int, Int>?>(null)

        val uiState: StateFlow<SettingsUiState> =
            combine(settingsRepository.settings, isSyncing, syncSummary) { settings, syncing, summary ->
                SettingsUiState(
                    settings = settings,
                    isSyncingCommunityStops = syncing,
                    lastSyncWasOnline = summary?.first,
                    lastSyncUpdatedCount = summary?.second,
                    lastSyncUploadedCount = summary?.third,
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = SettingsUiState(),
            )

        fun setAlarmTone(
            uri: String?,
            title: String,
        ) {
            viewModelScope.launch { settingsRepository.updateAlarmTone(uri, title) }
        }

        fun setVibrationPattern(pattern: VibrationPattern) {
            viewModelScope.launch { settingsRepository.updateVibrationPattern(pattern) }
        }

        fun setAlarmVolumePercent(percent: Int) {
            viewModelScope.launch { settingsRepository.updateAlarmVolumePercent(percent) }
        }

        fun setGradualVolume(enabled: Boolean) {
            viewModelScope.launch { settingsRepository.updateGradualVolume(enabled) }
        }

        fun setPreWarningEnabled(enabled: Boolean) {
            viewModelScope.launch { settingsRepository.updatePreWarningEnabled(enabled) }
        }

        fun setDistanceUnit(unit: DistanceUnit) {
            viewModelScope.launch { settingsRepository.updateDistanceUnit(unit) }
        }

        fun setMapProvider(provider: MapProviderPreference) {
            viewModelScope.launch { settingsRepository.updateMapProvider(provider) }
        }

        fun setLanguage(language: AppLanguage) {
            viewModelScope.launch { settingsRepository.updateLanguage(language) }
        }

        fun setThemeMode(themeMode: ThemeMode) {
            viewModelScope.launch { settingsRepository.updateThemeMode(themeMode) }
        }

        fun triggerTestAlarm() {
            alarmDispatcher.triggerTestAlarm()
        }

        fun setCommunityStopsEnabled(enabled: Boolean) {
            viewModelScope.launch {
                settingsRepository.updateCommunityStopsEnabled(enabled)
                communitySyncScheduler.schedulePeriodicSync(enabled)
                if (!enabled) {
                    syncSummary.value = null
                }
            }
        }

        fun syncCommunityStopsNow() {
            if (isSyncing.value) return
            viewModelScope.launch {
                isSyncing.value = true
                val result =
                    stopRepository.syncNearbyStops(
                        center = GeoPoint.DHAKA_CENTER,
                        forceRefresh = true,
                    )
                stopRepository.refreshContributionCount()
                syncSummary.value =
                    Triple(
                        result.syncedFromNetwork,
                        result.stopsUpdated,
                        result.pendingActionsFlushed,
                    )
                isSyncing.value = false
            }
        }
    }
