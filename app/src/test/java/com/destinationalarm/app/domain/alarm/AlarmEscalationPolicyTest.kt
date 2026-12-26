package com.destinationalarm.app.domain.alarm

import com.destinationalarm.app.domain.model.VibrationPattern
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AlarmEscalationPolicyTest {
    @Test
    fun `gradual volume ramps from 30 percent up to configured volume within 5s`() {
        val start =
            AlarmEscalationPolicy.evaluate(
                elapsedSeconds = 0L,
                targetVolumePercent = 80,
                gradualIncrease = true,
                configuredVibration = VibrationPattern.STRONG_PULSE,
            )
        assertThat(start.isEscalated).isFalse()
        assertThat(start.volumeScalar).isWithin(0.02f).of(0.8f * 0.30f)

        val mid =
            AlarmEscalationPolicy.evaluate(
                elapsedSeconds = 2L,
                targetVolumePercent = 80,
                gradualIncrease = true,
                configuredVibration = VibrationPattern.STRONG_PULSE,
            )
        assertThat(mid.volumeScalar).isGreaterThan(start.volumeScalar)
        assertThat(mid.volumeScalar).isLessThan(0.8f)

        val steady =
            AlarmEscalationPolicy.evaluate(
                elapsedSeconds = 5L,
                targetVolumePercent = 80,
                gradualIncrease = true,
                configuredVibration = VibrationPattern.STRONG_PULSE,
            )
        assertThat(steady.volumeScalar).isWithin(0.001f).of(0.8f)
        assertThat(steady.isEscalated).isFalse()
        assertThat(AlarmEscalationPolicy.RAMP_DURATION_SECONDS).isAtMost(5L)
    }

    @Test
    fun `non-gradual alarm starts immediately at target volume`() {
        val snapshot =
            AlarmEscalationPolicy.evaluate(
                elapsedSeconds = 0L,
                targetVolumePercent = 70,
                gradualIncrease = false,
                configuredVibration = VibrationPattern.GENTLE,
            )
        assertThat(snapshot.volumeScalar).isWithin(0.001f).of(0.7f)
        assertThat(snapshot.effectiveVibration).isEqualTo(VibrationPattern.GENTLE)
    }

    @Test
    fun `escalates to 100 percent and continuous vibration after 60 seconds`() {
        val escalated =
            AlarmEscalationPolicy.evaluate(
                elapsedSeconds = 60L,
                targetVolumePercent = 50,
                gradualIncrease = true,
                configuredVibration = VibrationPattern.GENTLE,
            )
        assertThat(escalated.isEscalated).isTrue()
        assertThat(escalated.volumeScalar).isEqualTo(1.0f)
        assertThat(escalated.forceMaxSystemAlarmStream).isTrue()
        assertThat(escalated.effectiveVibration).isEqualTo(VibrationPattern.CONTINUOUS)
    }

    @Test
    fun `escalation enables strong pulse vibration even if vibration was turned off`() {
        val escalated =
            AlarmEscalationPolicy.evaluate(
                elapsedSeconds = 65L,
                targetVolumePercent = 60,
                gradualIncrease = false,
                configuredVibration = VibrationPattern.OFF,
            )
        assertThat(escalated.isEscalated).isTrue()
        assertThat(escalated.effectiveVibration).isEqualTo(VibrationPattern.STRONG_PULSE)
    }
}
