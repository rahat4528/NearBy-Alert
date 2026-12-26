package com.destinationalarm.app.ui.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.destinationalarm.app.BuildConfig
import com.destinationalarm.app.data.tracking.TrackingSessionManager
import com.destinationalarm.app.domain.model.AppSettings
import com.destinationalarm.app.domain.model.Destination
import com.destinationalarm.app.domain.model.DistanceUnit
import com.destinationalarm.app.domain.model.MapProviderPreference
import com.destinationalarm.app.domain.repository.DestinationRepository
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.domain.tracking.TrackingState
import com.destinationalarm.app.domain.trip.QuickAccessSyncGateway
import com.destinationalarm.app.domain.trip.StartTripResult
import com.destinationalarm.app.domain.trip.TripControlUseCase
import com.destinationalarm.app.service.ProductionAlarmDispatcher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val activeAlarm: Destination? = null,
    val tracking: TrackingState = TrackingState(),
    val favorites: List<Destination> = emptyList(),
    val recents: List<Destination> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val hasGoogleMapsKey: Boolean = BuildConfig.ENABLE_GOOGLE_MAPS && BuildConfig.MAPS_API_KEY.isNotBlank(),
)

@HiltViewModel
class HomeViewModel
    @Inject
    constructor(
        private val destinationRepository: DestinationRepository,
        private val settingsRepository: SettingsRepository,
        private val sessionManager: TrackingSessionManager,
        private val alarmDispatcher: ProductionAlarmDispatcher,
        private val tripControlUseCase: TripControlUseCase,
        private val quickAccessSyncGateway: QuickAccessSyncGateway,
    ) : ViewModel() {
        val uiState: StateFlow<HomeUiState> =
            combine(
                destinationRepository.observeActiveAlarm(),
                sessionManager.trackingState,
                destinationRepository.observeFavorites(),
                destinationRepository.observeRecents(),
                settingsRepository.settings,
            ) { activeAlarm, tracking, favorites, recents, settings ->
                HomeUiState(
                    activeAlarm = activeAlarm,
                    tracking = tracking,
                    favorites = favorites,
                    recents = recents.filterNot { it.isFavorite },
                    settings = settings,
                    hasGoogleMapsKey = BuildConfig.ENABLE_GOOGLE_MAPS && BuildConfig.MAPS_API_KEY.isNotBlank(),
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = HomeUiState(),
            )

        fun armSavedDestination(
            context: Context,
            destination: Destination,
            onStarted: () -> Unit,
            onBlocked: (StartTripResult) -> Unit,
        ) {
            viewModelScope.launch {
                val res =
                    tripControlUseCase.startTrip(
                        destinationId = destination.id,
                        useLastUsedRadius = false,
                    )
                if (res is StartTripResult.Started || res is StartTripResult.RequiresForegroundUiRoute) {
                    onStarted()
                } else {
                    onBlocked(res)
                }
            }
        }

        fun startTrackingActiveAlarm(
            context: Context,
            destination: Destination,
        ) {
            viewModelScope.launch {
                tripControlUseCase.startTrip(
                    destinationId = destination.id,
                    useLastUsedRadius = false,
                )
            }
        }

        fun triggerTestAlarm() {
            alarmDispatcher.triggerTestAlarm()
        }

        fun clearActiveAlarm(context: Context) {
            viewModelScope.launch {
                tripControlUseCase.cancelTrip()
            }
        }

        fun removeFavorite(destination: Destination) {
            viewModelScope.launch {
                destinationRepository.toggleFavorite(
                    id = destination.id,
                    isFavorite = false,
                    label = null,
                )
                quickAccessSyncGateway.refreshQuickAccessSurfaces()
            }
        }

        fun deleteDestination(destination: Destination) {
            viewModelScope.launch {
                // Deleting the armed stop would leave tracking running with no alarm to restore.
                if (uiState.value.activeAlarm?.id == destination.id) tripControlUseCase.cancelTrip()
                destinationRepository.deleteDestination(destination.id)
                quickAccessSyncGateway.refreshQuickAccessSurfaces()
            }
        }

        fun cycleMapProvider() {
            viewModelScope.launch {
                val current = uiState.value.settings.mapProvider
                val next =
                    when (current) {
                        MapProviderPreference.AUTO -> MapProviderPreference.OPEN_STREET_MAP
                        MapProviderPreference.OPEN_STREET_MAP -> MapProviderPreference.GOOGLE_MAPS
                        MapProviderPreference.GOOGLE_MAPS -> MapProviderPreference.AUTO
                    }
                settingsRepository.updateMapProvider(next)
            }
        }

        fun cycleDistanceUnit() {
            viewModelScope.launch {
                val current = uiState.value.settings.distanceUnit
                val next =
                    when (current) {
                        DistanceUnit.AUTO_METRIC -> DistanceUnit.METERS_ONLY
                        DistanceUnit.METERS_ONLY -> DistanceUnit.KILOMETERS_ONLY
                        DistanceUnit.KILOMETERS_ONLY -> DistanceUnit.AUTO_METRIC
                    }
                settingsRepository.updateDistanceUnit(next)
            }
        }
    }
