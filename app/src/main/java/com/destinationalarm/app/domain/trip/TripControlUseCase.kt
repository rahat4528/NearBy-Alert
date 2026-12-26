package com.destinationalarm.app.domain.trip

import com.destinationalarm.app.domain.repository.DestinationRepository
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.domain.tracking.TrackingStatus
import com.destinationalarm.app.domain.util.DistanceCalculator
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single source of truth for starting, cancelling, and reading trip state across the
 * Home UI, Picker, Home-Screen Widget, Quick Settings Tile, and Launcher Shortcuts.
 */
@Singleton
class TripControlUseCase
    @Inject
    constructor(
        private val destinationRepository: DestinationRepository,
        private val settingsRepository: SettingsRepository,
        private val runtimeGateway: TripRuntimeGateway,
        private val quickAccessSyncGateway: QuickAccessSyncGateway,
    ) {
        suspend fun getTripState(): QuickTripSnapshot {
            val settings = settingsRepository.settings.first()
            val favorites = destinationRepository.observeFavorites().first().take(3)
            val activeDbAlarm = destinationRepository.observeActiveAlarm().first()
            val runtimeState = runtimeGateway.currentTrackingState()
            val serviceAlive = runtimeGateway.isTrackingServiceAlive()
            val readiness = runtimeGateway.readinessStatus()

            // Reconcile persisted Room activeAlarm against actual live service state
            // so a widget or tile never shows stale "Tracking" UI after a crash/process kill.
            val isActuallyTracking = runtimeState.isTracking && serviceAlive
            val hasStaleStoppedTrip = activeDbAlarm != null && !isActuallyTracking
            val resolvedDestination =
                if (isActuallyTracking) {
                    runtimeState.destination ?: activeDbAlarm
                } else {
                    activeDbAlarm
                }

            return QuickTripSnapshot(
                isTracking = isActuallyTracking,
                hasStaleStoppedTrip = hasStaleStoppedTrip,
                activeDestination = resolvedDestination,
                remainingDistanceMeters = if (isActuallyTracking) runtimeState.remainingDistanceMeters else null,
                etaSeconds = if (isActuallyTracking) runtimeState.etaSeconds else null,
                status = if (isActuallyTracking) runtimeState.status else TrackingStatus.IDLE,
                topFavorites = favorites,
                permissionsMissing = !readiness.hasLocationPermission,
                gpsDisabled = !readiness.isGpsEnabled,
                distanceUnit = settings.distanceUnit,
            )
        }

        suspend fun startTrip(
            destinationId: Long? = null,
            useLastUsedRadius: Boolean = true,
        ): StartTripResult {
            val readiness = runtimeGateway.readinessStatus()
            if (!readiness.hasLocationPermission) {
                quickAccessSyncGateway.refreshQuickAccessSurfaces()
                return StartTripResult.PermissionsMissing
            }
            if (!readiness.isGpsEnabled) {
                quickAccessSyncGateway.refreshQuickAccessSurfaces()
                return StartTripResult.GpsDisabled
            }

            val baseTarget =
                if (destinationId != null && destinationId > 0L) {
                    destinationRepository.getDestinationById(destinationId)
                } else {
                    destinationRepository.observeFavorites().first().firstOrNull()
                } ?: return StartTripResult.DestinationNotFound

            val preparedTarget =
                if (useLastUsedRadius) {
                    val lastRadius =
                        DistanceCalculator.clampRadiusMeters(
                            settingsRepository.settings.first().defaultRadiusMeters,
                        )
                    baseTarget.copy(radiusMeters = lastRadius)
                } else {
                    baseTarget
                }

            val savedId = destinationRepository.setActiveAlarm(preparedTarget)
            val outcome = runtimeGateway.startTrackingService(savedId)
            quickAccessSyncGateway.refreshQuickAccessSurfaces()

            return when (outcome) {
                ServiceStartOutcome.STARTED -> StartTripResult.Started(preparedTarget.copy(id = savedId))
                ServiceStartOutcome.BLOCKED_BACKGROUND_RESTRICTION ->
                    StartTripResult.RequiresForegroundUiRoute(savedId)
            }
        }

        suspend fun cancelTrip(): Boolean {
            // Clear first: the watchdog restarts tracking for as long as an active trip is saved.
            try {
                destinationRepository.clearActiveAlarm()
            } finally {
                runtimeGateway.stopTrackingService()
            }
            quickAccessSyncGateway.refreshQuickAccessSurfaces()
            return true
        }
    }
