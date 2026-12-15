package com.destinationalarm.app.domain.tracking

enum class DetectedActivityType {
    UNKNOWN,
    IN_VEHICLE,
    STILL,
    WALKING,
    ON_BICYCLE,
}

enum class DutyCycleMode {
    INITIAL_ACQUISITION,
    HIGH_PRECISION_APPROACH,
    STALE_RECOVERY,
    BALANCED_MOVING,
    RELAXED_FAR_STILL,
}

data class LocationPolicyInput(
    val distanceToDestinationMeters: Double?,
    val selectedRadiusMeters: Int,
    val currentSpeedMps: Float,
    val detectedActivity: DetectedActivityType,
    val accuracyMeters: Float,
    val timeSinceLastFixMs: Long,
)

data class LocationPolicyState(
    val currentMode: DutyCycleMode = DutyCycleMode.INITIAL_ACQUISITION,
    val pendingDowngradeMode: DutyCycleMode? = null,
    val pendingDowngradeCount: Int = 0,
) {
    companion object {
        val INITIAL = LocationPolicyState(currentMode = DutyCycleMode.INITIAL_ACQUISITION)
    }
}

data class LocationPolicyDecision(
    val intervalMs: Long,
    val minUpdateIntervalMs: Long,
    val useHighAccuracy: Boolean,
    val mode: DutyCycleMode,
    val reason: String,
    val maxSafeIntervalMs: Long,
    val updatedState: LocationPolicyState,
)
