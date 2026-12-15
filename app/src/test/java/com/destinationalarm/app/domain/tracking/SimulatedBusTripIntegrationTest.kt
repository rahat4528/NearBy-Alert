package com.destinationalarm.app.domain.tracking

import com.destinationalarm.app.domain.alarm.AlarmEscalationPolicy
import com.destinationalarm.app.domain.health.HealthCheckInput
import com.destinationalarm.app.domain.health.TrackingHealthEvaluator
import com.destinationalarm.app.domain.model.GeoPoint
import com.destinationalarm.app.domain.model.VibrationPattern
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * End-to-end simulation of a Dhaka bus moving from Uttara toward Farmgate,
 * including a sudden detour, poor-accuracy GPS jump, fast highway lookahead,
 * double-fix confirmation, and unacknowledged 60s escalation.
 */
class SimulatedBusTripIntegrationTest {
    @Test
    fun `simulates full Dhaka bus route detour and verifies alarm triggers once`() {
        val targetFarmgate = GeoPoint(23.7561, 90.3872)
        val config =
            TriggerConfig(
                target = targetFarmgate,
                radiusMeters = 300,
                enableDoubleRadiusPreWarning = true,
            )
        val engine = AlarmTriggerEngine()
        val etaCalc = EtaCalculator()
        var state = TriggerState()

        val events = mutableListOf<TriggerEvent>()

        // Simulated GPS fixes (lat, lon, accuracy, speedMps, timestampMs)
        val simulatedRoute =
            listOf(
                // 1. Uttara House Building (~13.3 km away, relaxed 30s tier)
                LocationFix(23.8759, 90.3996, accuracyMeters = 18f, speedMetersPerSecond = 11f, timestampMs = 0L),
                // 2. Kuril Bishwa Road (~7.9 km away, balanced 10s tier)
                LocationFix(23.8206, 90.4208, accuracyMeters = 15f, speedMetersPerSecond = 14f, timestampMs = 30_000L),
                // 3. Sudden detour via Hatirjheel + noisy cell-tower jump inside Farmgate (accuracy 350m -> ignored!)
                LocationFix(23.7562, 90.3873, accuracyMeters = 350f, speedMetersPerSecond = 0f, timestampMs = 45_000L),
                // 4. Fast approach ~1.1 km away at 20 m/s (72 km/h): speed * 60s = 1200m > 300m -> Approaching!
                LocationFix(23.7660, 90.3872, accuracyMeters = 12f, speedMetersPerSecond = 20f, timestampMs = 60_000L),
                // 5. First in-radius fix (~150m north) -> waits for 2nd fix
                LocationFix(23.7574, 90.3872, accuracyMeters = 10f, speedMetersPerSecond = 8f, timestampMs = 62_000L),
                // 6. Second consecutive in-radius fix (~80m north) -> FinalAlarm!
                LocationFix(23.7568, 90.3872, accuracyMeters = 9f, speedMetersPerSecond = 6f, timestampMs = 63_500L),
                // 7. Bus continues past Farmgate -> must NOT fire a second alarm
                LocationFix(23.7555, 90.3872, accuracyMeters = 10f, speedMetersPerSecond = 7f, timestampMs = 65_000L),
            )

        val observedTiers = mutableListOf<LocationPriorityTier>()
        for (fix in simulatedRoute) {
            val eval = engine.evaluate(fix, config, state)
            state = eval.updatedState
            if (eval.ignoredReason == null && eval.distanceMeters != null) {
                etaCalc.recordSpeed(fix.speedMetersPerSecond)
                observedTiers +=
                    AdaptiveLocationPolicy.specForDistance(
                        eval.distanceMeters,
                        config.radiusMeters,
                    ).tier
            }
            if (eval.event != TriggerEvent.None) {
                events += eval.event
            }
        }

        // Verify adaptive GPS transitioned from FAR -> MID -> NEAR
        assertThat(observedTiers).containsAtLeast(
            LocationPriorityTier.FAR_RELAXED,
            LocationPriorityTier.MID_BALANCED,
            LocationPriorityTier.NEAR_HIGH_ACCURACY,
        ).inOrder()

        // Verify exactly 1 ApproachingWarning (fast speed lookahead) + 1 FinalAlarm
        assertThat(events).hasSize(2)
        assertThat(events[0]).isInstanceOf(TriggerEvent.ApproachingWarning::class.java)
        val approaching = events[0] as TriggerEvent.ApproachingWarning
        assertThat(approaching.reason).isEqualTo(ApproachingReason.FAST_BUS_SPEED_LOOKAHEAD)
        assertThat(events[1]).isInstanceOf(TriggerEvent.FinalAlarm::class.java)
        assertThat(state.hasFiredFinalAlarm).isTrue()

        // Verify alarm escalation if passenger sleeps for 60s
        val escalated =
            AlarmEscalationPolicy.evaluate(
                elapsedSeconds = 60L,
                targetVolumePercent = 70,
                gradualIncrease = true,
                configuredVibration = VibrationPattern.STRONG_PULSE,
            )
        assertThat(escalated.isEscalated).isTrue()
        assertThat(escalated.volumeScalar).isEqualTo(1.0f)

        // Verify health evaluator stays clean during active healthy tracking
        val health =
            TrackingHealthEvaluator.evaluate(
                HealthCheckInput(
                    isTrackingActive = true,
                    isGpsEnabled = true,
                    hasFineLocationPermission = true,
                    hasBackgroundLocationPermission = true,
                    batteryPercent = 48,
                    isCharging = false,
                    lastValidFixTimestampMs = 63_500L,
                    trackingStartedTimestampMs = 0L,
                    nowMs = 65_000L,
                ),
            )
        assertThat(health).isEmpty()
    }
}
