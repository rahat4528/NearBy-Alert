package com.destinationalarm.app.domain.trip

import com.destinationalarm.app.domain.model.Destination
import com.destinationalarm.app.domain.model.DistanceUnit
import com.destinationalarm.app.domain.tracking.TrackingState
import com.destinationalarm.app.domain.tracking.TrackingStatus

data class TripReadinessStatus(
    val hasLocationPermission: Boolean,
    val hasBackgroundLocation: Boolean,
    val hasNotifications: Boolean,
    val isGpsEnabled: Boolean,
)

enum class ServiceStartOutcome {
    STARTED,
    BLOCKED_BACKGROUND_RESTRICTION,
}

sealed interface StartTripResult {
    data class Started(val destination: Destination) : StartTripResult

    data class RequiresForegroundUiRoute(val destinationId: Long) : StartTripResult

    data object PermissionsMissing : StartTripResult

    data object GpsDisabled : StartTripResult

    data object DestinationNotFound : StartTripResult
}

data class QuickTripSnapshot(
    val isTracking: Boolean,
    val hasStaleStoppedTrip: Boolean,
    val activeDestination: Destination?,
    val remainingDistanceMeters: Double?,
    val etaSeconds: Long?,
    val status: TrackingStatus,
    val topFavorites: List<Destination>,
    val permissionsMissing: Boolean,
    val gpsDisabled: Boolean,
    val distanceUnit: DistanceUnit,
)

interface TripRuntimeGateway {
    fun currentTrackingState(): TrackingState

    fun isTrackingServiceAlive(): Boolean

    fun readinessStatus(): TripReadinessStatus

    fun startTrackingService(destinationId: Long): ServiceStartOutcome

    fun stopTrackingService()
}

interface QuickAccessSyncGateway {
    suspend fun refreshQuickAccessSurfaces()
}
