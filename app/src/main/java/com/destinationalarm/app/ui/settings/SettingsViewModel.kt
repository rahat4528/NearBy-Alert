package com.destinationalarm.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.destinationalarm.app.BuildConfig
import com.destinationalarm.app.domain.model.AppLanguage
import com.destinationalarm.app.domain.model.AppSettings
import com.destinationalarm.app.domain.model.DistanceUnit
import com.destinationalarm.app.domain.model.MapProviderPreference
import com.destinationalarm.app.domain.model.ThemeMode
import com.destinationalarm.app.domain.model.VibrationPattern
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.service.ProductionAlarmDispatcher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val hasGoogleMapsKey: Boolean = BuildConfig.ENABLE_GOOGLE_MAPS && BuildConfig.MAPS_API_KEY.isNotBlank()
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val alarmDispatcher: ProductionAlarmDispatcher
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = settingsRepository.settings
        .map { SettingsUiState(settings = it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = SettingsUiState()
        )

    fun setAlarmTone(uri: String?, title: String) {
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
}
