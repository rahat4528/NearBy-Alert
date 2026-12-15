package com.destinationalarm.app.domain.tracking

import com.destinationalarm.app.domain.model.GeoPoint
import com.destinationalarm.app.domain.util.DistanceCalculator
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Replays a recorded Dhaka trip CSV through [LocationPolicy] and [AlarmTriggerEngine]
 * to verify duty-cycling decisions never delay or miss the arrival alarm.
 */
class SimulatedPolicyCsvReplayTest {
    private val recordedTripCsv =
        """
        timestamp_ms,iso_utc,entry_type,event_type,latitude,longitude,accuracy_m,speed_mps,distance_m,battery_pct,service_state,trigger_state,dest_name,dest_lat,dest_lng,dest_radius_m,note
        1700000000000,2023-11-14T22:13:20Z,FIX,NONE,23.8759,90.3996,15.0,0.0,13380.0,88,TRACKING,consec=0,Farmgate,23.7561,90.3872,300,
        1700000045000,2023-11-14T22:14:05Z,FIX,NONE,23.8758,90.3996,14.0,0.2,13370.0,88,TRACKING,consec=0,Farmgate,23.7561,90.3872,300,
        1700000090000,2023-11-14T22:14:50Z,FIX,NONE,23.8434,90.3978,12.0,18.0,9770.0,87,TRACKING,consec=0,Farmgate,23.7561,90.3872,300,
        1700000120000,2023-11-14T22:15:20Z,FIX,NONE,23.7776,90.4054,18.0,0.0,3020.0,87,TRACKING,consec=0,Farmgate,23.7561,90.3872,300,
        1700000130000,2023-11-14T22:15:30Z,FIX,NONE,23.7750,90.4020,160.0,5.0,2600.0,87,TRACKING,consec=0,Farmgate,23.7561,90.3872,300,
        1700000135000,2023-11-14T22:15:35Z,FIX,NONE,23.7660,90.3872,11.0,19.0,1100.0,86,TRACKING,consec=0,Farmgate,23.7561,90.3872,300,
        1700000137000,2023-11-14T22:15:37Z,FIX,NONE,23.7575,90.3872,10.0,9.0,155.0,86,TRACKING,consec=1,Farmgate,23.7561,90.3872,300,
        1700000139000,2023-11-14T22:15:39Z,FIX,NONE,23.7568,90.3872,9.0,7.0,78.0,86,ALARM_TRIGGERED,consec=2,Farmgate,23.7561,90.3872,300,
        """.trimIndent()

    @Test
    fun `replaying recorded trip CSV respects safety invariant and fires alarm on time`() {
        val policy = LocationPolicy()
        val triggerEngine = AlarmTriggerEngine()

        val rows = recordedTripCsv.lines().drop(1).filter { it.isNotBlank() }
        val destination = GeoPoint(23.7561, 90.3872)
        val radiusMeters = 300
        val config = TriggerConfig(target = destination, radiusMeters = radiusMeters)

        // Activity sequence matching each CSV row:
        // far STILL -> far STILL -> airport fast IN_VEHICLE -> Mohakhali traffic STILL ->
        // noisy GPS -> highway approach UNKNOWN -> inside #1 -> inside #2
        val activities =
            listOf(
                DetectedActivityType.STILL,
                DetectedActivityType.STILL,
                DetectedActivityType.IN_VEHICLE,
                DetectedActivityType.STILL,
                DetectedActivityType.UNKNOWN,
                DetectedActivityType.UNKNOWN,
                DetectedActivityType.IN_VEHICLE,
                DetectedActivityType.IN_VEHICLE,
            )

        var policyState = LocationPolicyState.INITIAL
        var triggerState = TriggerState()
        var lastFixMs: Long? = null
        val modesObserved = mutableListOf<DutyCycleMode>()
        val firedEvents = mutableListOf<TriggerEvent>()

        rows.forEachIndexed { idx, line ->
            val cols = line.split(",")
            val ts = cols[0].toLong()
            val lat = cols[4].toDouble()
            val lng = cols[5].toDouble()
            val acc = cols[6].toFloat()
            val speed = cols[7].toFloat()

            val distance =
                DistanceCalculator.haversineDistanceMeters(
                    lat,
                    lng,
                    destination.latitude,
                    destination.longitude,
                )
            val dtMs = lastFixMs?.let { ts - it } ?: 0L
            lastFixMs = ts

            val decision =
                policy.evaluate(
                    LocationPolicyInput(
                        distanceToDestinationMeters = distance,
                        selectedRadiusMeters = radiusMeters,
                        currentSpeedMps = speed,
                        detectedActivity = activities[idx],
                        accuracyMeters = acc,
                        timeSinceLastFixMs = dtMs,
                    ),
                    policyState,
                )
            policyState = decision.updatedState
            modesObserved += decision.mode

            // Verify safety invariant on every replayed row
            val worstCaseTravel =
                (decision.intervalMs / 1000.0) * LocationPolicy.WORST_CASE_SPEED_WITH_SAFETY_MPS
            assertThat(worstCaseTravel).isAtMost(distance + radiusMeters + 0.5)

            // Traffic STILL at Mohakhali (3 km) must NOT switch to RELAXED_FAR_STILL
            if (idx == 3) {
                assertThat(decision.mode).isEqualTo(DutyCycleMode.BALANCED_MOVING)
            }

            val eval =
                triggerEngine.evaluate(
                    LocationFix(lat, lng, acc, speed, ts),
                    config,
                    triggerState,
                )
            triggerState = eval.updatedState
            if (eval.event != TriggerEvent.None) {
                firedEvents += eval.event
            }
        }

        assertThat(modesObserved).contains(DutyCycleMode.RELAXED_FAR_STILL)
        assertThat(modesObserved).contains(DutyCycleMode.STALE_RECOVERY)
        assertThat(modesObserved).contains(DutyCycleMode.HIGH_PRECISION_APPROACH)
        assertThat(firedEvents.filterIsInstance<TriggerEvent.ApproachingWarning>()).hasSize(1)
        assertThat(firedEvents.filterIsInstance<TriggerEvent.FinalAlarm>()).hasSize(1)
        assertThat(triggerState.hasFiredFinalAlarm).isTrue()
    }
}
