package com.destinationalarm.app.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.destinationalarm.app.data.health.DevicePermissionStatus
import com.destinationalarm.app.data.health.SystemHealthMonitor
import com.destinationalarm.app.domain.model.AppSettings
import com.destinationalarm.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OnboardingUiState(
    val permissionStatus: DevicePermissionStatus? = null,
    val settings: AppSettings = AppSettings(),
)

@HiltViewModel
class OnboardingViewModel
    @Inject
    constructor(
        private val systemHealthMonitor: SystemHealthMonitor,
        private val settingsRepository: SettingsRepository,
    ) : ViewModel() {
        private val statusFlow = MutableStateFlow(systemHealthMonitor.getPermissionAndSystemStatus())

        val uiState: StateFlow<OnboardingUiState> =
            combine(
                statusFlow,
                settingsRepository.settings,
            ) { status, settings ->
                OnboardingUiState(permissionStatus = status, settings = settings)
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = OnboardingUiState(permissionStatus = statusFlow.value),
            )

        fun refreshStatus() {
            statusFlow.value = systemHealthMonitor.getPermissionAndSystemStatus()
        }

        fun completeOnboarding(onCompleted: () -> Unit) {
            viewModelScope.launch {
                settingsRepository.setOnboardingCompleted(true)
                onCompleted()
            }
        }
    }
