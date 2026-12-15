package com.destinationalarm.app.domain.tracking

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import kotlin.random.Random

class LocationPolicyTest {
    private val policy = LocationPolicy()

    private data class ScenarioCase(
        val name: String,
        val input: LocationPolicyInput,
        val initialState: LocationPolicyState = LocationPolicyState.INITIAL,
        val expectedMode: DutyCycleMode,
        val expectedHighAccuracy: Boolean,
        val minIntervalMs: Long,
        val maxIntervalMs: Long,
        val reasonContains: String,
    )

    @Test
    fun `table-driven scenarios cover far, near, traffic STILL, walking, poor GPS, and unknown activity`() {
        val cases =
            listOf(
                ScenarioCase(
                    name = "No fix yet uses initial acquisition",
                    input =
                        LocationPolicyInput(
                            distanceToDestinationMeters = null,
                            selectedRadiusMeters = 500,
                            currentSpeedMps = 0f,
                            detectedActivity = DetectedActivityType.UNKNOWN,
                            accuracyMeters = 0f,
                            timeSinceLastFixMs = 0L,
                        ),
                    expectedMode = DutyCycleMode.INITIAL_ACQUISITION,
                    expectedHighAccuracy = true,
                    minIntervalMs = 2_000L,
                    maxIntervalMs = 5_000L,
                    reasonContains = "initial",
                ),
                ScenarioCase(
                    name = "Far away + STILL relaxes interval significantly (never off)",
                    input =
                        LocationPolicyInput(
                            distanceToDestinationMeters = 25_000.0,
                            selectedRadiusMeters = 500,
                            currentSpeedMps = 0f,
                            detectedActivity = DetectedActivityType.STILL,
                            accuracyMeters = 15f,
                            timeSinceLastFixMs = 5_000L,
                        ),
                    initialState =
                        LocationPolicyState(
                            currentMode = DutyCycleMode.BALANCED_MOVING,
                            pendingDowngradeMode = DutyCycleMode.RELAXED_FAR_STILL,
                            pendingDowngradeCount = 1,
                        ),
                    expectedMode = DutyCycleMode.RELAXED_FAR_STILL,
                    expectedHighAccuracy = false,
                    minIntervalMs = 35_000L,
                    maxIntervalMs = 60_000L,
                    reasonContains = "still",
                ),
                ScenarioCase(
                    name = "Stuck in Dhaka traffic (STILL at 1.5 km) stays HIGH_PRECISION_APPROACH",
                    input =
                        LocationPolicyInput(
                            distanceToDestinationMeters = 1_500.0,
                            selectedRadiusMeters = 300,
                            currentSpeedMps = 0f,
                            detectedActivity = DetectedActivityType.STILL,
                            accuracyMeters = 12f,
                            timeSinceLastFixMs = 2_000L,
                        ),
                    expectedMode = DutyCycleMode.HIGH_PRECISION_APPROACH,
                    expectedHighAccuracy = true,
                    minIntervalMs = 1_000L,
                    maxIntervalMs = 2_000L,
                    reasonContains = "approach",
                ),
                ScenarioCase(
                    name = "Stuck in traffic (STILL at 5 km) stays BALANCED_MOVING (never off)",
                    input =
                        LocationPolicyInput(
                            distanceToDestinationMeters = 5_000.0,
                            selectedRadiusMeters = 500,
                            currentSpeedMps = 0.2f,
                            detectedActivity = DetectedActivityType.STILL,
                            accuracyMeters = 18f,
                            timeSinceLastFixMs = 10_000L,
                        ),
                    expectedMode = DutyCycleMode.BALANCED_MOVING,
                    expectedHighAccuracy = false,
                    minIntervalMs = 8_000L,
                    maxIntervalMs = 15_000L,
                    reasonContains = "traffic",
                ),
                ScenarioCase(
                    name = "Fast highway bus (22 m/s) at 6 km escalates to high precision",
                    input =
                        LocationPolicyInput(
                            distanceToDestinationMeters = 6_000.0,
                            selectedRadiusMeters = 500,
                            currentSpeedMps = 22f,
                            detectedActivity = DetectedActivityType.IN_VEHICLE,
                            accuracyMeters = 10f,
                            timeSinceLastFixMs = 5_000L,
                        ),
                    expectedMode = DutyCycleMode.HIGH_PRECISION_APPROACH,
                    expectedHighAccuracy = true,
                    minIntervalMs = 1_000L,
                    maxIntervalMs = 3_000L,
                    reasonContains = "fast",
                ),
                ScenarioCase(
                    name = "Activity UNKNOWN (permission declined) falls back to distance + speed",
                    input =
                        LocationPolicyInput(
                            distanceToDestinationMeters = 12_000.0,
                            selectedRadiusMeters = 500,
                            currentSpeedMps = 10f,
                            detectedActivity = DetectedActivityType.UNKNOWN,
                            accuracyMeters = 16f,
                            timeSinceLastFixMs = 15_000L,
                        ),
                    expectedMode = DutyCycleMode.BALANCED_MOVING,
                    expectedHighAccuracy = false,
                    minIntervalMs = 15_000L,
                    maxIntervalMs = 30_000L,
                    reasonContains = "far",
                ),
                ScenarioCase(
                    name = "Walking far away uses relaxed balanced polling",
                    input =
                        LocationPolicyInput(
                            distanceToDestinationMeters = 6_000.0,
                            selectedRadiusMeters = 300,
                            currentSpeedMps = 1.4f,
                            detectedActivity = DetectedActivityType.WALKING,
                            accuracyMeters = 12f,
                            timeSinceLastFixMs = 10_000L,
                        ),
                    expectedMode = DutyCycleMode.BALANCED_MOVING,
                    expectedHighAccuracy = false,
                    minIntervalMs = 15_000L,
                    maxIntervalMs = 30_000L,
                    reasonContains = "walking",
                ),
                ScenarioCase(
                    name = "Cycling at 4 km uses balanced moving",
                    input =
                        LocationPolicyInput(
                            distanceToDestinationMeters = 4_000.0,
                            selectedRadiusMeters = 300,
                            currentSpeedMps = 5.5f,
                            detectedActivity = DetectedActivityType.ON_BICYCLE,
                            accuracyMeters = 14f,
                            timeSinceLastFixMs = 8_000L,
                        ),
                    expectedMode = DutyCycleMode.BALANCED_MOVING,
                    expectedHighAccuracy = false,
                    minIntervalMs = 6_000L,
                    maxIntervalMs = 12_000L,
                    reasonContains = "bicycle",
                ),
                ScenarioCase(
                    name = "Poor GPS accuracy within 5 km triggers STALE_RECOVERY high accuracy",
                    input =
                        LocationPolicyInput(
                            distanceToDestinationMeters = 4_000.0,
                            selectedRadiusMeters = 500,
                            currentSpeedMps = 8f,
                            detectedActivity = DetectedActivityType.IN_VEHICLE,
                            accuracyMeters = 180f,
                            timeSinceLastFixMs = 10_000L,
                        ),
                    expectedMode = DutyCycleMode.STALE_RECOVERY,
                    expectedHighAccuracy = true,
                    minIntervalMs = 1_500L,
                    maxIntervalMs = 3_000L,
                    reasonContains = "accuracy",
                ),
                ScenarioCase(
                    name = "Stale fix (> 60s) within 10 km triggers STALE_RECOVERY",
                    input =
                        LocationPolicyInput(
                            distanceToDestinationMeters = 7_500.0,
                            selectedRadiusMeters = 500,
                            currentSpeedMps = 0f,
                            detectedActivity = DetectedActivityType.UNKNOWN,
                            accuracyMeters = 20f,
                            timeSinceLastFixMs = 75_000L,
                        ),
                    expectedMode = DutyCycleMode.STALE_RECOVERY,
                    expectedHighAccuracy = true,
                    minIntervalMs = 1_500L,
                    maxIntervalMs = 3_000L,
                    reasonContains = "stale",
                ),
                ScenarioCase(
                    name = "Tiny 10m radius at 15m away is safety-clamped below 500ms",
                    input =
                        LocationPolicyInput(
                            distanceToDestinationMeters = 15.0,
                            selectedRadiusMeters = 10,
                            currentSpeedMps = 5f,
                            detectedActivity = DetectedActivityType.IN_VEHICLE,
                            accuracyMeters = 8f,
                            timeSinceLastFixMs = 1_000L,
                        ),
                    expectedMode = DutyCycleMode.HIGH_PRECISION_APPROACH,
                    expectedHighAccuracy = true,
                    minIntervalMs = 250L,
                    maxIntervalMs = 450L,
                    reasonContains = "safety-clamped",
                ),
            )

        for (case in cases) {
            val decision = policy.evaluate(case.input, case.initialState)
            assertWithMessage(case.name).that(decision.mode).isEqualTo(case.expectedMode)
            assertWithMessage(case.name).that(decision.useHighAccuracy).isEqualTo(case.expectedHighAccuracy)
            assertWithMessage(case.name).that(decision.intervalMs).isAtLeast(case.minIntervalMs)
            assertWithMessage(case.name).that(decision.intervalMs).isAtMost(case.maxIntervalMs)
            assertWithMessage(case.name).that(decision.reason.lowercase()).contains(case.reasonContains)
        }
    }

    @Test
    fun `hysteresis prevents flapping on single downgrade observation while allowing immediate escalation`() {
        val approachState = LocationPolicyState(currentMode = DutyCycleMode.HIGH_PRECISION_APPROACH)

        // Single observation just outside 2 km -> stays HIGH_PRECISION_APPROACH (pending downgrade 1)
        val firstRelax =
            policy.evaluate(
                LocationPolicyInput(
                    distanceToDestinationMeters = 2_400.0,
                    selectedRadiusMeters = 300,
                    currentSpeedMps = 6f,
                    detectedActivity = DetectedActivityType.IN_VEHICLE,
                    accuracyMeters = 12f,
                    timeSinceLastFixMs = 1_500L,
                ),
                approachState,
            )
        assertThat(firstRelax.mode).isEqualTo(DutyCycleMode.HIGH_PRECISION_APPROACH)
        assertThat(firstRelax.updatedState.pendingDowngradeCount).isEqualTo(1)

        // Second consecutive observation -> now relaxes to BALANCED_MOVING
        val secondRelax =
            policy.evaluate(
                LocationPolicyInput(
                    distanceToDestinationMeters = 2_600.0,
                    selectedRadiusMeters = 300,
                    currentSpeedMps = 6f,
                    detectedActivity = DetectedActivityType.IN_VEHICLE,
                    accuracyMeters = 12f,
                    timeSinceLastFixMs = 1_500L,
                ),
                firstRelax.updatedState,
            )
        assertThat(secondRelax.mode).isEqualTo(DutyCycleMode.BALANCED_MOVING)

        // Escalation back to HIGH_PRECISION_APPROACH is immediate (0 delay!)
        val escalate =
            policy.evaluate(
                LocationPolicyInput(
                    distanceToDestinationMeters = 1_900.0,
                    selectedRadiusMeters = 300,
                    currentSpeedMps = 10f,
                    detectedActivity = DetectedActivityType.IN_VEHICLE,
                    accuracyMeters = 12f,
                    timeSinceLastFixMs = 10_000L,
                ),
                secondRelax.updatedState,
            )
        assertThat(escalate.mode).isEqualTo(DutyCycleMode.HIGH_PRECISION_APPROACH)
    }

    @Test
    fun `property test verifies 100 kmh safety factor 2 invariant across 1500 randomized states`() {
        val rng = Random(42)
        val activities = DetectedActivityType.entries
        val worstCaseSpeedWithFactor2Mps = (100_000.0 / 3600.0) * 2.0 // ~55.5556 m/s

        repeat(1500) { idx ->
            val radius = rng.nextInt(10, 20_001)
            // Sample distances from just outside radius up to 50 km
            val distance =
                if (idx % 3 == 0) {
                    radius + rng.nextDouble(0.5, 100.0)
                } else {
                    radius + rng.nextDouble(0.5, 30_000.0)
                }
            val speed = rng.nextFloat() * 35f
            val activity = activities[rng.nextInt(activities.size)]
            val accuracy = rng.nextFloat() * 300f + 1f
            val timeSinceLastFix = rng.nextLong(500L, 180_000L)

            val decision =
                policy.evaluate(
                    LocationPolicyInput(
                        distanceToDestinationMeters = distance,
                        selectedRadiusMeters = radius,
                        currentSpeedMps = speed,
                        detectedActivity = activity,
                        accuracyMeters = accuracy,
                        timeSinceLastFixMs = timeSinceLastFix,
                    ),
                    LocationPolicyState.INITIAL,
                )

            // Worst-case travel distance between two fixes must never cross from outside radius
            // to past the far side of the destination circle (distance + radius).
            val worstCaseTravelMeters = (decision.intervalMs / 1000.0) * worstCaseSpeedWithFactor2Mps
            val spanToClearMeters = distance + radius
            assertWithMessage(
                "trial=$idx dist=$distance radius=$radius activity=$activity intervalMs=${decision.intervalMs}",
            )
                .that(worstCaseTravelMeters)
                .isAtMost(spanToClearMeters + 0.5)
            assertThat(decision.minUpdateIntervalMs).isAtMost(decision.intervalMs)
        }
    }
}
