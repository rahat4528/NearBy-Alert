package com.destinationalarm.app.domain.tracking

import com.destinationalarm.app.domain.model.GeoPoint
import com.destinationalarm.app.domain.util.DistanceCalculator
import kotlin.math.roundToLong

data class LocationFix(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val speedMetersPerSecond: Float,
    val timestampMs: Long,
    /** Monotonic fix time. Unlike [timestampMs] it never jumps when the wall clock is corrected. */
    val elapsedRealtimeMs: Long = timestampMs,
) {
    val point: GeoPoint
        get() = GeoPoint(latitude, longitude)
}

data class TriggerConfig(
    val target: GeoPoint,
    val radiusMeters: Int,
    val maxAcceptableAccuracyMeters: Float = DEFAULT_MAX_ACCURACY_METERS,
    val requiredConsecutiveFixes: Int = DEFAULT_CONSECUTIVE_FIXES,
    val smartWarningLookaheadSeconds: Int = DEFAULT_LOOKAHEAD_SECONDS,
    val enableDoubleRadiusPreWarning: Boolean = true,
) {
    val clampedRadiusMeters: Int
        get() = DistanceCalculator.clampRadiusMeters(radiusMeters)

    /**
     * A 300 m error is useless for a 100 m radius but harmless for a 1 km one, so large radii
     * tolerate proportionally coarser fixes instead of going blind when GPS is weak.
     */
    val effectiveMaxAccuracyMeters: Float
        get() =
            maxOf(
                maxAcceptableAccuracyMeters,
                minOf(clampedRadiusMeters / RADIUS_ACCURACY_DIVISOR, MAX_SCALED_ACCURACY_METERS),
            )

    companion object {
        private const val RADIUS_ACCURACY_DIVISOR = 3f
        private const val MAX_SCALED_ACCURACY_METERS = 1_000f
        const val DEFAULT_MAX_ACCURACY_METERS = 100f
        const val DEFAULT_CONSECUTIVE_FIXES = 2
        const val DEFAULT_LOOKAHEAD_SECONDS = 60
    }
}

data class TriggerState(
    val consecutiveInRadiusCount: Int = 0,
    val hasFiredApproachingWarning: Boolean = false,
    val hasFiredFinalAlarm: Boolean = false,
    val lastValidDistanceMeters: Double? = null,
    val lastValidFixTimestampMs: Long? = null,
    val lastFixElapsedMs: Long? = null,
    val lastOutsidePoint: GeoPoint? = null,
    val lastOutsideElapsedMs: Long? = null,
)

enum class FixIgnoredReason {
    INVALID_COORDINATES,
    POOR_ACCURACY,
    DUPLICATE_FIX,
    ALREADY_TRIGGERED,
}

enum class ApproachingReason {
    FAST_BUS_SPEED_LOOKAHEAD,
    DOUBLE_RADIUS_PROXIMITY,
}

sealed interface TriggerEvent {
    data object None : TriggerEvent

    data class ApproachingWarning(
        val distanceMeters: Double,
        val etaSeconds: Long?,
        val reason: ApproachingReason,
    ) : TriggerEvent

    data class FinalAlarm(
        val distanceMeters: Double,
    ) : TriggerEvent
}

data class TriggerEvaluation(
    val updatedState: TriggerState,
    val distanceMeters: Double?,
    val ignoredReason: FixIgnoredReason? = null,
    val event: TriggerEvent = TriggerEvent.None,
)

/**
 * Pure Kotlin geofence/alarm trigger engine.
 * - Uses Haversine straight-line distance (independent of bus route changes).
 * - Filters poor-accuracy fixes so cell-tower jumps do not trigger false alarms.
 * - Requires [TriggerConfig.requiredConsecutiveFixes] consecutive in-radius fixes (default 2).
 * - Fires when the bus passed through the radius between two fixes (small radius or GPS gap).
 * - Fires an early approaching warning when speed * 60s exceeds the selected radius (or within 2x radius).
 * - Fires the final alarm strictly once per trip.
 */
class AlarmTriggerEngine {
    fun evaluate(
        fix: LocationFix,
        config: TriggerConfig,
        currentState: TriggerState,
    ): TriggerEvaluation {
        if (!isValidCoordinate(fix.latitude, fix.longitude)) {
            return TriggerEvaluation(
                updatedState = currentState,
                distanceMeters = null,
                ignoredReason = FixIgnoredReason.INVALID_COORDINATES,
            )
        }

        if (currentState.hasFiredFinalAlarm) {
            return TriggerEvaluation(
                updatedState = currentState,
                distanceMeters = currentState.lastValidDistanceMeters,
                ignoredReason = FixIgnoredReason.ALREADY_TRIGGERED,
            )
        }

        if (!isAcceptableAccuracy(fix.accuracyMeters, config.effectiveMaxAccuracyMeters)) {
            return TriggerEvaluation(
                updatedState = currentState,
                distanceMeters = null,
                ignoredReason = FixIgnoredReason.POOR_ACCURACY,
            )
        }

        // Fused location re-delivers its cached fix whenever the request changes. The same reading
        // twice is not a confirmation.
        if (currentState.lastFixElapsedMs != null && fix.elapsedRealtimeMs <= currentState.lastFixElapsedMs) {
            return TriggerEvaluation(
                updatedState = currentState,
                distanceMeters = null,
                ignoredReason = FixIgnoredReason.DUPLICATE_FIX,
            )
        }

        val radius = config.clampedRadiusMeters.toDouble()
        val distance = DistanceCalculator.haversineDistanceMeters(fix.point, config.target)

        if (distance <= radius) {
            val nextCount = currentState.consecutiveInRadiusCount + 1
            if (nextCount >= config.requiredConsecutiveFixes.coerceAtLeast(1)) {
                return TriggerEvaluation(
                    updatedState =
                        currentState.copy(
                            consecutiveInRadiusCount = nextCount,
                            hasFiredFinalAlarm = true,
                            lastValidDistanceMeters = distance,
                            lastValidFixTimestampMs = fix.timestampMs,
                            lastFixElapsedMs = fix.elapsedRealtimeMs,
                        ),
                    distanceMeters = distance,
                    event = TriggerEvent.FinalAlarm(distanceMeters = distance),
                )
            }

            // First in-radius fix: wait for confirmation fix, optionally fire approaching if not sent yet
            val approachingEvent =
                if (!currentState.hasFiredApproachingWarning) {
                    TriggerEvent.ApproachingWarning(
                        distanceMeters = distance,
                        etaSeconds = estimateSimpleEta(distance, fix.speedMetersPerSecond),
                        reason = approachingReasonFor(fix.speedMetersPerSecond, radius, config),
                    )
                } else {
                    TriggerEvent.None
                }

            return TriggerEvaluation(
                updatedState =
                    currentState.copy(
                        consecutiveInRadiusCount = nextCount,
                        hasFiredApproachingWarning =
                            currentState.hasFiredApproachingWarning ||
                                approachingEvent is TriggerEvent.ApproachingWarning,
                        lastValidDistanceMeters = distance,
                        lastValidFixTimestampMs = fix.timestampMs,
                        lastFixElapsedMs = fix.elapsedRealtimeMs,
                    ),
                distanceMeters = distance,
                event = approachingEvent,
            )
        }

        if (passedThroughRadius(fix, config.target, radius, currentState)) {
            return TriggerEvaluation(
                updatedState =
                    currentState.copy(
                        hasFiredFinalAlarm = true,
                        lastValidDistanceMeters = distance,
                        lastValidFixTimestampMs = fix.timestampMs,
                        lastFixElapsedMs = fix.elapsedRealtimeMs,
                    ),
                distanceMeters = distance,
                event = TriggerEvent.FinalAlarm(distanceMeters = distance),
            )
        }

        // Outside radius: reset consecutive in-radius streak
        val lookaheadMeters =
            (fix.speedMetersPerSecond.coerceAtLeast(0f)) *
                config.smartWarningLookaheadSeconds
        val fastBusExceedsRadius =
            lookaheadMeters > radius &&
                distance <= (radius + lookaheadMeters)
        val insideDoubleRadius =
            config.enableDoubleRadiusPreWarning &&
                distance <= (radius * 2.0)

        val shouldWarn =
            !currentState.hasFiredApproachingWarning &&
                (fastBusExceedsRadius || insideDoubleRadius)

        val event =
            if (shouldWarn) {
                val reason =
                    if (fastBusExceedsRadius) {
                        ApproachingReason.FAST_BUS_SPEED_LOOKAHEAD
                    } else {
                        ApproachingReason.DOUBLE_RADIUS_PROXIMITY
                    }
                TriggerEvent.ApproachingWarning(
                    distanceMeters = distance,
                    etaSeconds = estimateSimpleEta(distance, fix.speedMetersPerSecond),
                    reason = reason,
                )
            } else {
                TriggerEvent.None
            }

        return TriggerEvaluation(
            updatedState =
                currentState.copy(
                    consecutiveInRadiusCount = 0,
                    hasFiredApproachingWarning = currentState.hasFiredApproachingWarning || shouldWarn,
                    lastValidDistanceMeters = distance,
                    lastValidFixTimestampMs = fix.timestampMs,
                    lastFixElapsedMs = fix.elapsedRealtimeMs,
                    lastOutsidePoint = fix.point,
                    lastOutsideElapsedMs = fix.elapsedRealtimeMs,
                ),
            distanceMeters = distance,
            event = event,
        )
    }

    /**
     * True when the straight line from the last outside fix to this outside fix crosses the radius.
     * Without this, a bus that crosses a 20 m circle between 1.5 s fixes, or loses GPS around the
     * stop, never produces two in-radius fixes and the passenger sleeps past it.
     * Implausibly fast jumps are treated as GPS noise.
     */
    private fun passedThroughRadius(
        fix: LocationFix,
        target: GeoPoint,
        radiusMeters: Double,
        state: TriggerState,
    ): Boolean {
        val from = state.lastOutsidePoint ?: return false
        val fromMs = state.lastOutsideElapsedMs ?: return false
        val seconds = (fix.elapsedRealtimeMs - fromMs) / 1_000.0
        if (seconds <= 0.0) return false
        val speedMps = DistanceCalculator.haversineDistanceMeters(from, fix.point) / seconds
        return speedMps <= MAX_PLAUSIBLE_SPEED_MPS &&
            DistanceCalculator.distanceToSegmentMeters(target, from, fix.point) <= radiusMeters
    }

    private fun isValidCoordinate(
        lat: Double,
        lon: Double,
    ): Boolean = lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0

    private fun isAcceptableAccuracy(
        accuracyMeters: Float,
        maxAccuracyMeters: Float,
    ): Boolean = accuracyMeters.isFinite() && accuracyMeters > 0f && accuracyMeters <= maxAccuracyMeters

    private fun estimateSimpleEta(
        distanceMeters: Double,
        speedMps: Float,
    ): Long? {
        if (!speedMps.isFinite() || speedMps < 0.5f) return null
        return (distanceMeters / speedMps).roundToLong().coerceAtLeast(0L)
    }

    private fun approachingReasonFor(
        speedMps: Float,
        radiusMeters: Double,
        config: TriggerConfig,
    ): ApproachingReason {
        val lookahead = speedMps.coerceAtLeast(0f) * config.smartWarningLookaheadSeconds
        return if (lookahead > radiusMeters) {
            ApproachingReason.FAST_BUS_SPEED_LOOKAHEAD
        } else {
            ApproachingReason.DOUBLE_RADIUS_PROXIMITY
        }
    }

    private companion object {
        const val MAX_PLAUSIBLE_SPEED_MPS = 45.0 // 162 km/h
    }
}
