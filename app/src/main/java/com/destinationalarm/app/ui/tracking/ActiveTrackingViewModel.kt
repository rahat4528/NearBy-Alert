package com.destinationalarm.app.ui.tracking

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.destinationalarm.app.BuildConfig
import com.destinationalarm.app.data.tracking.TrackingSessionManager
import com.destinationalarm.app.domain.model.AppSettings
import com.destinationalarm.app.domain.repository.DestinationRepository
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.domain.tracking.TrackingState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ActiveTrackingUiState(
    val tracking: TrackingState = TrackingState(),
    val settings: AppSettings = AppSettings(),
    val hasGoogleMapsKey: Boolean = BuildConfig.MAPS_API_KEY.isNotBlank()
)

@HiltViewModel
class ActiveTrackingViewModel @Inject constructor(
    private val sessionManager: TrackingSessionManager,
    private val destinationRepository: DestinationRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    val uiState: StateFlow<ActiveTrackingUiState> = combine(
        sessionManager.trackingState,
        destinationRepository.observeActiveAlarm(),
        settingsRepository.settings
    ) { tracking, activeDbDest, settings ->
        val effectiveTracking = if (tracking.destination == null && activeDbDest != null) {
            tracking.copy(destination = activeDbDest)
        } else {
            tracking
        }
        ActiveTrackingUiState(
            tracking = effectiveTracking,
            settings = settings,
            hasGoogleMapsKey = BuildConfig.MAPS_API_KEY.isNotBlank()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ActiveTrackingUiState()
    )

    fun ensureTrackingStarted(context: Context) {
        viewModelScope.launch {
            val current = sessionManager.trackingState.value
            if (!current.isTracking) {
                val active = destinationRepository.observeActiveAlarm().first()
                if (active != null) {
                    sessionManager.startTrackingService(context, active.id)
                }
            }
        }
    }

    fun cancelTrip(context: Context, onCancelled: () -> Unit) {
        viewModelScope.launch {
            sessionManager.stopTrackingService(context)
            destinationRepository.clearActiveAlarm()
            onCancelled()
        }
    }
}
