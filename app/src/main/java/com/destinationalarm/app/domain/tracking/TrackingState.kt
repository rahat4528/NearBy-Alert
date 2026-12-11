package com.destinationalarm.app.domain.tracking

import com.destinationalarm.app.domain.health.HealthWarning
import com.destinationalarm.app.domain.model.Destination
import com.destinationalarm.app.domain.model.GeoPoint

enum class TrackingStatus {
    IDLE,
    TRACKING,
    APPROACHING,
    ALARM_TRIGGERED,
    SIGNAL_WEAK
}

data class TrackingState(
    val isTracking: Boolean = false,
    val destination: Destination? = null,
    val currentLocation: GeoPoint? = null,
    val remainingDistanceMeters: Double? = null,
    val etaSeconds: Long? = null,
    val accuracyMeters: Float? = null,
    val speedMps: Float? = null,
    val locationTier: LocationPriorityTier = LocationPriorityTier.MID_BALANCED,
    val status: TrackingStatus = TrackingStatus.IDLE,
    val trackingStartedTimestampMs: Long? = null,
    val lastValidFixTimestampMs: Long? = null,
    val consecutiveInRadiusCount: Int = 0,
    val approachingWarningSent: Boolean = false,
    val alarmTriggered: Boolean = false,
    val healthWarnings: List<HealthWarning> = emptyList()
)
