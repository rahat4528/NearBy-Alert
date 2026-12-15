package com.destinationalarm.app.domain.tracking

enum class LocationPriorityTier {
    FAR_RELAXED,
    MID_BALANCED,
    NEAR_HIGH_ACCURACY,
}

data class AdaptiveLocationRequestSpec(
    val tier: LocationPriorityTier,
    val intervalMs: Long,
    val minUpdateIntervalMs: Long,
    val useHighAccuracy: Boolean,
)

/**
 * Adapts GPS polling frequency to remaining straight-line distance to save battery
 * on long-distance bus trips while switching to 1-2 s precision near the stop.
 */
object AdaptiveLocationPolicy {
    const val FAR_THRESHOLD_METERS = 10_000.0
    const val NEAR_THRESHOLD_METERS = 2_000.0

    fun specForDistance(
        remainingDistanceMeters: Double?,
        radiusMeters: Int,
    ): AdaptiveLocationRequestSpec {
        // Also ensure near-tier activates early if user picked a large radius (> 2 km)
        val nearCutoff = maxOf(NEAR_THRESHOLD_METERS, radiusMeters * 1.5)
        return when {
            remainingDistanceMeters == null ->
                AdaptiveLocationRequestSpec(
                    tier = LocationPriorityTier.MID_BALANCED,
                    intervalMs = 10_000L,
                    minUpdateIntervalMs = 5_000L,
                    useHighAccuracy = false,
                )
            remainingDistanceMeters <= nearCutoff ->
                AdaptiveLocationRequestSpec(
                    tier = LocationPriorityTier.NEAR_HIGH_ACCURACY,
                    intervalMs = 1_500L,
                    minUpdateIntervalMs = 1_000L,
                    useHighAccuracy = true,
                )
            remainingDistanceMeters <= FAR_THRESHOLD_METERS ->
                AdaptiveLocationRequestSpec(
                    tier = LocationPriorityTier.MID_BALANCED,
                    intervalMs = 10_000L,
                    minUpdateIntervalMs = 5_000L,
                    useHighAccuracy = false,
                )
            else ->
                AdaptiveLocationRequestSpec(
                    tier = LocationPriorityTier.FAR_RELAXED,
                    intervalMs = 30_000L,
                    minUpdateIntervalMs = 15_000L,
                    useHighAccuracy = false,
                )
        }
    }
}
