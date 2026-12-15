package com.destinationalarm.app.domain.tracking

import com.destinationalarm.app.domain.util.DistanceCalculator
import kotlin.math.floor

/**
 * Pure Kotlin activity-aware, speed-aware GPS duty-cycling policy with asymmetric hysteresis
 * and a hard mathematical safety ceiling (100 km/h worst-case bus speed x 2 safety factor).
 *
 * Never switches tracking off on [DetectedActivityType.STILL] because Dhaka buses stuck
 * in traffic frequently report STILL before suddenly moving again.
 */
class LocationPolicy {
    fun evaluate(
        input: LocationPolicyInput,
        state: LocationPolicyState,
    ): LocationPolicyDecision {
        val radius = DistanceCalculator.clampRadiusMeters(input.selectedRadiusMeters)
        val distance = input.distanceToDestinationMeters
        val maxSafeMs = computeMaxSafeIntervalMs(distance, radius)

        val candidate = selectCandidate(input, radius)
        val transition =
            applyAsymmetricHysteresis(
                currentMode = state.currentMode,
                candidateMode = candidate.mode,
                pendingMode = state.pendingDowngradeMode,
                pendingCount = state.pendingDowngradeCount,
                hasValidDistance = distance != null,
            )

        val resolvedMode = transition.first
        val nextState = transition.second

        // If hysteresis held us in a higher-precision mode than candidate, use that mode's spec
        val effectiveSpec =
            if (resolvedMode == candidate.mode) {
                candidate
            } else {
                specForHeldMode(resolvedMode, input, radius)
            }

        val clampedIntervalMs = minOf(effectiveSpec.intervalMs, maxSafeMs)
        val wasClamped = clampedIntervalMs < effectiveSpec.intervalMs
        val finalMinUpdateMs = minOf(effectiveSpec.minUpdateIntervalMs, clampedIntervalMs)
        val finalReason =
            if (wasClamped) {
                "${effectiveSpec.reason}; safety-clamped to ${clampedIntervalMs}ms"
            } else {
                effectiveSpec.reason
            }

        return LocationPolicyDecision(
            intervalMs = clampedIntervalMs,
            minUpdateIntervalMs = finalMinUpdateMs,
            useHighAccuracy = effectiveSpec.useHighAccuracy || wasClamped,
            mode = resolvedMode,
            reason = finalReason,
            maxSafeIntervalMs = maxSafeMs,
            updatedState = nextState,
        )
    }

    private data class CandidateSpec(
        val mode: DutyCycleMode,
        val intervalMs: Long,
        val minUpdateIntervalMs: Long,
        val useHighAccuracy: Boolean,
        val reason: String,
    )

    private fun selectCandidate(
        input: LocationPolicyInput,
        radius: Int,
    ): CandidateSpec {
        val distance = input.distanceToDestinationMeters
        if (distance == null) {
            return CandidateSpec(
                mode = DutyCycleMode.INITIAL_ACQUISITION,
                intervalMs = INITIAL_INTERVAL_MS,
                minUpdateIntervalMs = 1_500L,
                useHighAccuracy = true,
                reason = "Initial GPS acquisition before first distance fix",
            )
        }

        val speed = input.currentSpeedMps.coerceAtLeast(0f)
        val approachCutoff = maxOf(NEAR_APPROACH_METERS, radius * 2.0)

        // 1. Close approach OR fast highway bus approaching within ~5 min lookahead
        if (distance <= approachCutoff) {
            return CandidateSpec(
                mode = DutyCycleMode.HIGH_PRECISION_APPROACH,
                intervalMs = APPROACH_INTERVAL_MS,
                minUpdateIntervalMs = 1_000L,
                useHighAccuracy = true,
                reason = "Close approach (<= ${approachCutoff.toInt()}m)",
            )
        }

        val fastSpeedWarningRange = maxOf(FAST_HIGHWAY_MIN_RANGE_METERS, speed * 120.0 + radius)
        if (speed >= FAST_BUS_SPEED_MPS && distance <= fastSpeedWarningRange) {
            return CandidateSpec(
                mode = DutyCycleMode.HIGH_PRECISION_APPROACH,
                intervalMs = FAST_HIGHWAY_INTERVAL_MS,
                minUpdateIntervalMs = 1_000L,
                useHighAccuracy = true,
                reason = "Fast moving vehicle (${(speed * 3.6f).toInt()} km/h) approaching",
            )
        }

        // 2. Poor GPS accuracy or stale fix within mid-range -> bump precision to recover lock
        if (distance <= STALE_RECOVERY_DISTANCE_METERS) {
            if (input.timeSinceLastFixMs >= STALE_FIX_THRESHOLD_MS) {
                return CandidateSpec(
                    mode = DutyCycleMode.STALE_RECOVERY,
                    intervalMs = RECOVERY_INTERVAL_MS,
                    minUpdateIntervalMs = 1_000L,
                    useHighAccuracy = true,
                    reason = "Stale GPS fix (${input.timeSinceLastFixMs / 1000}s since fix)",
                )
            }
            if (input.accuracyMeters > POOR_ACCURACY_THRESHOLD_METERS) {
                return CandidateSpec(
                    mode = DutyCycleMode.STALE_RECOVERY,
                    intervalMs = RECOVERY_INTERVAL_MS,
                    minUpdateIntervalMs = 1_000L,
                    useHighAccuracy = true,
                    reason = "Poor GPS accuracy (${input.accuracyMeters.toInt()}m) recovery",
                )
            }
        }

        // 3. Activity + distance duty cycling (STILL only relaxes when destination is FAR)
        return when (input.detectedActivity) {
            DetectedActivityType.STILL -> {
                if (distance > FAR_STILL_DISTANCE_METERS && speed < STATIONARY_SPEED_MPS) {
                    CandidateSpec(
                        mode = DutyCycleMode.RELAXED_FAR_STILL,
                        intervalMs = FAR_STILL_INTERVAL_MS,
                        minUpdateIntervalMs = 20_000L,
                        useHighAccuracy = false,
                        reason = "Far (>10km) and STILL — relaxed battery saver",
                    )
                } else {
                    CandidateSpec(
                        mode = DutyCycleMode.BALANCED_MOVING,
                        intervalMs = TRAFFIC_STILL_INTERVAL_MS,
                        minUpdateIntervalMs = 5_000L,
                        useHighAccuracy = false,
                        reason = "STILL in possible traffic (<=10km) — keeping balanced tracking",
                    )
                }
            }
            DetectedActivityType.WALKING -> {
                val interval = if (distance > MID_DISTANCE_METERS) 20_000L else 10_000L
                CandidateSpec(
                    mode = DutyCycleMode.BALANCED_MOVING,
                    intervalMs = interval,
                    minUpdateIntervalMs = 5_000L,
                    useHighAccuracy = false,
                    reason = "Activity WALKING at ${distance.toInt()}m",
                )
            }
            DetectedActivityType.ON_BICYCLE -> {
                val interval = if (distance > FAR_STILL_DISTANCE_METERS) 15_000L else 8_000L
                CandidateSpec(
                    mode = DutyCycleMode.BALANCED_MOVING,
                    intervalMs = interval,
                    minUpdateIntervalMs = 4_000L,
                    useHighAccuracy = false,
                    reason = "Activity ON_BICYCLE at ${distance.toInt()}m",
                )
            }
            DetectedActivityType.IN_VEHICLE,
            DetectedActivityType.UNKNOWN,
            -> {
                if (distance > FAR_STILL_DISTANCE_METERS) {
                    CandidateSpec(
                        mode = DutyCycleMode.BALANCED_MOVING,
                        intervalMs = FAR_MOVING_INTERVAL_MS,
                        minUpdateIntervalMs = 10_000L,
                        useHighAccuracy = false,
                        reason = "Far (>10km) moving/unknown activity",
                    )
                } else {
                    CandidateSpec(
                        mode = DutyCycleMode.BALANCED_MOVING,
                        intervalMs = MID_MOVING_INTERVAL_MS,
                        minUpdateIntervalMs = 4_000L,
                        useHighAccuracy = false,
                        reason = "Mid-range (2-10km) balanced tracking",
                    )
                }
            }
        }
    }

    private fun specForHeldMode(
        heldMode: DutyCycleMode,
        input: LocationPolicyInput,
        radius: Int,
    ): CandidateSpec =
        when (heldMode) {
            DutyCycleMode.HIGH_PRECISION_APPROACH ->
                CandidateSpec(
                    mode = DutyCycleMode.HIGH_PRECISION_APPROACH,
                    intervalMs = APPROACH_INTERVAL_MS,
                    minUpdateIntervalMs = 1_000L,
                    useHighAccuracy = true,
                    reason = "Hysteresis holding high-precision approach",
                )
            DutyCycleMode.STALE_RECOVERY ->
                CandidateSpec(
                    mode = DutyCycleMode.STALE_RECOVERY,
                    intervalMs = RECOVERY_INTERVAL_MS,
                    minUpdateIntervalMs = 1_000L,
                    useHighAccuracy = true,
                    reason = "Hysteresis holding recovery precision",
                )
            DutyCycleMode.BALANCED_MOVING ->
                CandidateSpec(
                    mode = DutyCycleMode.BALANCED_MOVING,
                    intervalMs = MID_MOVING_INTERVAL_MS,
                    minUpdateIntervalMs = 4_000L,
                    useHighAccuracy = false,
                    reason =
                        "Hysteresis holding balanced (${input.distanceToDestinationMeters?.toInt() ?: radius}m)",
                )
            DutyCycleMode.INITIAL_ACQUISITION ->
                CandidateSpec(
                    mode = DutyCycleMode.INITIAL_ACQUISITION,
                    intervalMs = INITIAL_INTERVAL_MS,
                    minUpdateIntervalMs = 1_500L,
                    useHighAccuracy = true,
                    reason = "Initial acquisition",
                )
            DutyCycleMode.RELAXED_FAR_STILL ->
                CandidateSpec(
                    mode = DutyCycleMode.RELAXED_FAR_STILL,
                    intervalMs = FAR_STILL_INTERVAL_MS,
                    minUpdateIntervalMs = 20_000L,
                    useHighAccuracy = false,
                    reason = "Relaxed far STILL",
                )
        }

    private fun applyAsymmetricHysteresis(
        currentMode: DutyCycleMode,
        candidateMode: DutyCycleMode,
        pendingMode: DutyCycleMode?,
        pendingCount: Int,
        hasValidDistance: Boolean,
    ): Pair<DutyCycleMode, LocationPolicyState> {
        // Exiting INITIAL_ACQUISITION happens immediately once first GPS distance is known
        if (currentMode == DutyCycleMode.INITIAL_ACQUISITION && hasValidDistance) {
            return candidateMode to LocationPolicyState(currentMode = candidateMode)
        }

        val currentRank = modePrecisionRank(currentMode)
        val candidateRank = modePrecisionRank(candidateMode)

        // Immediate escalation (or staying in same mode)
        if (candidateRank >= currentRank) {
            return candidateMode to
                LocationPolicyState(
                    currentMode = candidateMode,
                    pendingDowngradeMode = null,
                    pendingDowngradeCount = 0,
                )
        }

        // Downgrading precision requires CONSECUTIVE_DOWNGRADES_REQUIRED matching observations
        val nextCount = if (pendingMode == candidateMode) pendingCount + 1 else 1
        return if (nextCount >= CONSECUTIVE_DOWNGRADES_REQUIRED) {
            candidateMode to
                LocationPolicyState(
                    currentMode = candidateMode,
                    pendingDowngradeMode = null,
                    pendingDowngradeCount = 0,
                )
        } else {
            currentMode to
                LocationPolicyState(
                    currentMode = currentMode,
                    pendingDowngradeMode = candidateMode,
                    pendingDowngradeCount = nextCount,
                )
        }
    }

    private fun modePrecisionRank(mode: DutyCycleMode): Int =
        when (mode) {
            DutyCycleMode.RELAXED_FAR_STILL -> 0
            DutyCycleMode.BALANCED_MOVING -> 1
            DutyCycleMode.INITIAL_ACQUISITION -> 2
            DutyCycleMode.STALE_RECOVERY -> 3
            DutyCycleMode.HIGH_PRECISION_APPROACH -> 4
        }

    companion object {
        const val WORST_CASE_BUS_SPEED_MPS = 100_000.0 / 3600.0 // 27.7778 m/s
        const val SAFETY_FACTOR = 2.0
        const val WORST_CASE_SPEED_WITH_SAFETY_MPS = WORST_CASE_BUS_SPEED_MPS * SAFETY_FACTOR // ~55.5556 m/s
        const val MIN_SAFE_CLAMP_MS = 250L

        private const val CONSECUTIVE_DOWNGRADES_REQUIRED = 2

        private const val NEAR_APPROACH_METERS = 2_000.0
        private const val MID_DISTANCE_METERS = 5_000.0
        private const val FAR_STILL_DISTANCE_METERS = 10_000.0
        private const val STALE_RECOVERY_DISTANCE_METERS = 10_000.0
        private const val FAST_HIGHWAY_MIN_RANGE_METERS = 6_500.0

        private const val FAST_BUS_SPEED_MPS = 15.0f // 54 km/h
        private const val STATIONARY_SPEED_MPS = 1.5f
        private const val POOR_ACCURACY_THRESHOLD_METERS = 100f
        private const val STALE_FIX_THRESHOLD_MS = 60_000L

        private const val INITIAL_INTERVAL_MS = 3_000L
        private const val APPROACH_INTERVAL_MS = 1_500L
        private const val FAST_HIGHWAY_INTERVAL_MS = 2_000L
        private const val RECOVERY_INTERVAL_MS = 2_000L
        private const val MID_MOVING_INTERVAL_MS = 10_000L
        private const val TRAFFIC_STILL_INTERVAL_MS = 10_000L
        private const val FAR_MOVING_INTERVAL_MS = 20_000L
        private const val FAR_STILL_INTERVAL_MS = 45_000L

        fun computeMaxSafeIntervalMs(
            distanceMeters: Double?,
            radiusMeters: Int,
        ): Long {
            if (distanceMeters == null) return INITIAL_INTERVAL_MS
            val safeSpanMeters =
                (distanceMeters.coerceAtLeast(0.0) + radiusMeters.toDouble())
                    .coerceAtLeast(radiusMeters.toDouble())
            val rawMs = floor((safeSpanMeters / WORST_CASE_SPEED_WITH_SAFETY_MPS) * 1000.0).toLong()
            return rawMs.coerceAtLeast(MIN_SAFE_CLAMP_MS)
        }
    }
}
