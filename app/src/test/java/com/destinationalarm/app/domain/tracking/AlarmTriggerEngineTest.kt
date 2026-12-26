package com.destinationalarm.app.domain.tracking

import com.destinationalarm.app.domain.model.GeoPoint
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AlarmTriggerEngineTest {
    private val engine = AlarmTriggerEngine()
    private val farmgate = GeoPoint(23.7561, 90.3872)

    private var clockMs = 0L

    /** Each fix is 2 s after the previous one unless a test sets [timeMs] itself. */
    private fun fixAt(
        lat: Double,
        lon: Double,
        accuracy: Float = 15f,
        speedMps: Float = 8f,
        timeMs: Long = (clockMs + 2_000L).also { clockMs = it },
    ) = LocationFix(
        latitude = lat,
        longitude = lon,
        accuracyMeters = accuracy,
        speedMetersPerSecond = speedMps,
        timestampMs = timeMs,
    )

    @Test
    fun `poor accuracy fix is ignored without breaking consecutive streak`() {
        val config = TriggerConfig(target = farmgate, radiusMeters = 300)
        // Fix 1 inside radius (good accuracy)
        val first =
            engine.evaluate(
                fix = fixAt(23.7565, 90.3872, accuracy = 15f),
                config = config,
                currentState = TriggerState(),
            )
        assertThat(first.updatedState.consecutiveInRadiusCount).isEqualTo(1)
        assertThat(first.event).isNotInstanceOf(TriggerEvent.FinalAlarm::class.java)

        // Poor accuracy fix (> 100m) far away -> ignored, streak preserved
        val noisy =
            engine.evaluate(
                fix = fixAt(23.8000, 90.4000, accuracy = 250f),
                config = config,
                currentState = first.updatedState,
            )
        assertThat(noisy.ignoredReason).isEqualTo(FixIgnoredReason.POOR_ACCURACY)
        assertThat(noisy.updatedState.consecutiveInRadiusCount).isEqualTo(1)

        // Fix 2 inside radius -> triggers FinalAlarm!
        val second =
            engine.evaluate(
                fix = fixAt(23.7562, 90.3872, accuracy = 12f),
                config = config,
                currentState = noisy.updatedState,
            )
        assertThat(second.event).isInstanceOf(TriggerEvent.FinalAlarm::class.java)
        assertThat(second.updatedState.hasFiredFinalAlarm).isTrue()
    }

    @Test
    fun `requires 2 consecutive in-radius fixes and resets streak on out-of-radius fix`() {
        val config = TriggerConfig(target = farmgate, radiusMeters = 300)

        // Single in-radius GPS jump
        val jumpIn =
            engine.evaluate(
                fix = fixAt(23.7563, 90.3872, accuracy = 20f),
                config = config,
                currentState = TriggerState(),
            )
        assertThat(jumpIn.updatedState.consecutiveInRadiusCount).isEqualTo(1)
        assertThat(jumpIn.event).isNotInstanceOf(TriggerEvent.FinalAlarm::class.java)

        // Next fix is outside radius (~900m north) -> resets streak to 0
        val backOut =
            engine.evaluate(
                fix = fixAt(23.7642, 90.3872, accuracy = 15f),
                config = config,
                currentState = jumpIn.updatedState,
            )
        assertThat(backOut.updatedState.consecutiveInRadiusCount).isEqualTo(0)

        // Entering once again should only reach count=1, NOT fire FinalAlarm yet
        val reEnterFirst =
            engine.evaluate(
                fix = fixAt(23.7563, 90.3872, accuracy = 15f),
                config = config,
                currentState = backOut.updatedState,
            )
        assertThat(reEnterFirst.updatedState.consecutiveInRadiusCount).isEqualTo(1)
        assertThat(reEnterFirst.event).isNotInstanceOf(TriggerEvent.FinalAlarm::class.java)
    }

    @Test
    fun `smart warning fires early when speed times 60s exceeds radius`() {
        // Radius = 300m, fast highway bus at 20 m/s (72 km/h) -> speed * 60s = 1200m > 300m
        // At ~1100m away (outside 2x radius of 600m, yet within 300m + 1200m = 1500m),
        // smart warning MUST fire early!
        val config =
            TriggerConfig(
                target = farmgate,
                radiusMeters = 300,
                enableDoubleRadiusPreWarning = true,
            )
        // ~1110m north of Farmgate
        val fastApproach =
            fixAt(
                lat = 23.7661,
                lon = 90.3872,
                accuracy = 12f,
                speedMps = 20f,
            )

        val eval = engine.evaluate(fastApproach, config, TriggerState())
        assertThat(eval.event).isInstanceOf(TriggerEvent.ApproachingWarning::class.java)
        val warning = eval.event as TriggerEvent.ApproachingWarning
        assertThat(warning.reason).isEqualTo(ApproachingReason.FAST_BUS_SPEED_LOOKAHEAD)
        assertThat(eval.updatedState.hasFiredApproachingWarning).isTrue()

        // Subsequent fix does not re-fire ApproachingWarning
        val nextEval = engine.evaluate(fastApproach.later(), config, eval.updatedState)
        assertThat(nextEval.event).isEqualTo(TriggerEvent.None)
    }

    @Test
    fun `final alarm fires strictly once per trip`() {
        val config = TriggerConfig(target = farmgate, radiusMeters = 500)
        val inside = fixAt(23.7561, 90.3872, accuracy = 10f)

        val e1 = engine.evaluate(inside, config, TriggerState())
        val e2 = engine.evaluate(inside.later(), config, e1.updatedState)
        assertThat(e2.event).isInstanceOf(TriggerEvent.FinalAlarm::class.java)

        val e3 = engine.evaluate(inside.later().later(), config, e2.updatedState)
        assertThat(e3.ignoredReason).isEqualTo(FixIgnoredReason.ALREADY_TRIGGERED)
        assertThat(e3.event).isEqualTo(TriggerEvent.None)
    }

    @Test
    fun `invalid coordinates are rejected safely`() {
        val config = TriggerConfig(target = farmgate, radiusMeters = 500)
        val invalid = fixAt(Double.NaN, 90.3872, accuracy = 10f)
        val eval = engine.evaluate(invalid, config, TriggerState())
        assertThat(eval.ignoredReason).isEqualTo(FixIgnoredReason.INVALID_COORDINATES)
        assertThat(eval.distanceMeters).isNull()
    }

    private fun LocationFix.later() =
        copy(timestampMs = timestampMs + 2_000L, elapsedRealtimeMs = elapsedRealtimeMs + 2_000L)

    private fun runFixes(
        config: TriggerConfig,
        vararg fixes: LocationFix,
    ): List<TriggerEvaluation> {
        var state = TriggerState()
        return fixes.map { fix -> engine.evaluate(fix, config, state).also { state = it.updatedState } }
    }

    @Test
    fun `cached fix delivered twice does not count as confirmation`() {
        val inside = fixAt(23.7563, 90.3872)
        val evals = runFixes(TriggerConfig(farmgate, 300), inside, inside)

        assertThat(evals[1].ignoredReason).isEqualTo(FixIgnoredReason.DUPLICATE_FIX)
        assertThat(evals[1].updatedState.consecutiveInRadiusCount).isEqualTo(1)
        assertThat(evals[1].event).isEqualTo(TriggerEvent.None)
    }

    @Test
    fun `wall clock moving backwards does not block the alarm`() {
        val evals =
            runFixes(
                TriggerConfig(farmgate, 300),
                fixAt(23.7563, 90.3872, timeMs = 100_000L).copy(elapsedRealtimeMs = 1_000L),
                fixAt(23.7562, 90.3872, timeMs = 40_000L).copy(elapsedRealtimeMs = 2_500L),
            )
        assertThat(evals[1].event).isInstanceOf(TriggerEvent.FinalAlarm::class.java)
    }

    @Test
    fun `fires when a moving bus crosses a small radius between two fixes`() {
        // 10 m radius, 14 m/s, 1.5 s apart: ~11 m north, then ~11 m south. Never inside the circle.
        val evals =
            runFixes(
                TriggerConfig(farmgate, 10),
                fixAt(23.7562, 90.3872, timeMs = 0L),
                fixAt(23.7560, 90.3872, timeMs = 1_500L),
            )
        assertThat(evals[1].event).isInstanceOf(TriggerEvent.FinalAlarm::class.java)
    }

    @Test
    fun `fires after GPS outage when bus has already passed the stop`() {
        // ~1.1 km north, 3 min without GPS, ~1.1 km south
        val evals =
            runFixes(
                TriggerConfig(farmgate, 300),
                fixAt(23.7661, 90.3872, timeMs = 0L),
                fixAt(23.7461, 90.3872, timeMs = 180_000L),
            )
        assertThat(evals[1].event).isInstanceOf(TriggerEvent.FinalAlarm::class.java)
    }

    @Test
    fun `fires after a single in-radius fix when bus leaves on the far side`() {
        val evals =
            runFixes(
                TriggerConfig(farmgate, 100),
                fixAt(23.7575, 90.3872, timeMs = 0L),
                fixAt(23.7561, 90.3872, timeMs = 10_000L),
                fixAt(23.7547, 90.3872, timeMs = 20_000L),
            )
        assertThat(evals[2].event).isInstanceOf(TriggerEvent.FinalAlarm::class.java)
    }

    @Test
    fun `single glitch into the radius and back out does not fire`() {
        val evals =
            runFixes(
                TriggerConfig(farmgate, 100),
                fixAt(23.7580, 90.3872, timeMs = 0L),
                fixAt(23.7561, 90.3872, timeMs = 10_000L),
                fixAt(23.7579, 90.3872, timeMs = 20_000L),
            )
        assertThat(evals.map { it.event }.filterIsInstance<TriggerEvent.FinalAlarm>()).isEmpty()
    }

    @Test
    fun `teleporting across the stop is treated as noise`() {
        // ~2.2 km in 2 s
        val evals =
            runFixes(
                TriggerConfig(farmgate, 300),
                fixAt(23.7661, 90.3872, timeMs = 0L),
                fixAt(23.7461, 90.3872, timeMs = 2_000L),
            )
        assertThat(evals[1].event).isNotInstanceOf(TriggerEvent.FinalAlarm::class.java)
    }

    @Test
    fun `bus passing on a parallel road outside the radius does not fire`() {
        // ~510 m east of the stop throughout
        val evals =
            runFixes(
                TriggerConfig(farmgate, 300),
                fixAt(23.7661, 90.3922, timeMs = 0L),
                fixAt(23.7461, 90.3922, timeMs = 120_000L),
            )
        assertThat(evals[1].event).isNotInstanceOf(TriggerEvent.FinalAlarm::class.java)
    }

    @Test
    fun `accuracy limit scales with large radii only`() {
        assertThat(TriggerConfig(farmgate, 300).effectiveMaxAccuracyMeters).isEqualTo(100f)
        assertThat(TriggerConfig(farmgate, 1_500).effectiveMaxAccuracyMeters).isEqualTo(500f)
        assertThat(TriggerConfig(farmgate, 20_000).effectiveMaxAccuracyMeters).isEqualTo(1_000f)

        val evals =
            runFixes(
                TriggerConfig(farmgate, 1_500),
                fixAt(23.7581, 90.3872, accuracy = 250f),
                fixAt(23.7580, 90.3872, accuracy = 250f),
            )
        assertThat(evals[1].event).isInstanceOf(TriggerEvent.FinalAlarm::class.java)
    }
}
