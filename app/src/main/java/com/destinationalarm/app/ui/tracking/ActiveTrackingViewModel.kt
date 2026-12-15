package com.destinationalarm.app.ui.tracking

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.destinationalarm.app.BuildConfig
import com.destinationalarm.app.data.health.SystemHealthMonitor
import com.destinationalarm.app.data.tracking.TrackingSessionManager
import com.destinationalarm.app.domain.health.HealthWarning
import com.destinationalarm.app.domain.model.AppSettings
import com.destinationalarm.app.domain.repository.DestinationRepository
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.domain.tracking.TrackingState
import com.destinationalarm.app.service.GeofenceManager
import com.destinationalarm.app.service.TrackingWatchdogScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ActiveTrackingUiState(
    val tracking: TrackingState = TrackingState(),
    val settings: AppSettings = AppSettings(),
    val healthWarnings: List<HealthWarning> = emptyList(),
    val hasGoogleMapsKey: Boolean = BuildConfig.MAPS_API_KEY.isNotBlank(),
)

@HiltViewModel
class ActiveTrackingViewModel
    @Inject
    constructor(
        private val sessionManager: TrackingSessionManager,
        private val destinationRepository: DestinationRepository,
        settingsRepository: SettingsRepository,
        private val systemHealthMonitor: SystemHealthMonitor,
        private val geofenceManager: GeofenceManager,
        private val watchdogScheduler: TrackingWatchdogScheduler,
    ) : ViewModel() {
        private val liveWarnings = MutableStateFlow<List<HealthWarning>>(emptyList())

        val uiState: StateFlow<ActiveTrackingUiState> =
            combine(
                sessionManager.trackingState,
                destinationRepository.observeActiveAlarm(),
                settingsRepository.settings,
                liveWarnings,
            ) { tracking, activeDbDest, settings, polledWarnings ->
                val effectiveTracking =
                    if (tracking.destination == null && activeDbDest != null) {
                        tracking.copy(destination = activeDbDest)
                    } else {
                        tracking
                    }
                val mergedWarnings = polledWarnings.ifEmpty { tracking.healthWarnings }
                ActiveTrackingUiState(
                    tracking = effectiveTracking,
                    settings = settings,
                    healthWarnings = mergedWarnings,
                    hasGoogleMapsKey = BuildConfig.MAPS_API_KEY.isNotBlank(),
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = ActiveTrackingUiState(),
            )

        init {
            viewModelScope.launch {
                while (isActive) {
                    refreshHealthWarnings()
                    delay(5_000L)
                }
            }
        }

        fun refreshHealthWarnings() {
            val current = sessionManager.trackingState.value
            liveWarnings.value =
                systemHealthMonitor.evaluateTrackingHealth(
                    trackingState = current,
                    trackingStartedTimestampMs = current.trackingStartedTimestampMs,
                )
        }

        fun ensureTrackingStarted(context: Context) {
            viewModelScope.launch {
                val current = sessionManager.trackingState.value
                if (!current.isTracking) {
                    val active = destinationRepository.observeActiveAlarm().first()
                    if (active != null) {
                        sessionManager.startTrackingService(context, active.id)
                    }
                }
                refreshHealthWarnings()
            }
        }

        fun cancelTrip(
            context: Context,
            onCancelled: () -> Unit,
        ) {
            viewModelScope.launch {
                sessionManager.stopTrackingService(context)
                geofenceManager.unregisterBackupGeofence()
                watchdogScheduler.cancelWatchdog()
                destinationRepository.clearActiveAlarm()
                onCancelled()
            }
        }
    }
