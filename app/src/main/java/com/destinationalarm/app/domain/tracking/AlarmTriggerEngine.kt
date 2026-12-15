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

    companion object {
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
)

enum class FixIgnoredReason {
    INVALID_COORDINATES,
    POOR_ACCURACY,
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

        if (!isAcceptableAccuracy(fix.accuracyMeters, config.maxAcceptableAccuracyMeters)) {
            return TriggerEvaluation(
                updatedState = currentState,
                distanceMeters = null,
                ignoredReason = FixIgnoredReason.POOR_ACCURACY,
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
                    ),
                distanceMeters = distance,
                event = approachingEvent,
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
                ),
            distanceMeters = distance,
            event = event,
        )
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
}
