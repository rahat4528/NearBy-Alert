package com.destinationalarm.app.domain.tracking

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class EtaCalculatorTest {
    @Test
    fun `estimates ETA from smoothed rolling speeds`() {
        val calc = EtaCalculator(windowSize = 3)
        calc.recordSpeed(10f) // 36 km/h
        calc.recordSpeed(10f)
        calc.recordSpeed(10f)

        val eta = calc.estimateEtaSeconds(remainingDistanceMeters = 3_000.0)
        assertThat(eta).isEqualTo(300L)
        assertThat(EtaCalculator.formatEta(eta)).isEqualTo("5 min")
    }

    @Test
    fun `ignores stationary noise and formats hours cleanly`() {
        val calc = EtaCalculator()
        calc.recordSpeed(0.2f)
        assertThat(calc.estimateEtaSeconds(1000.0)).isNull()
        assertThat(EtaCalculator.formatEta(null)).isEqualTo("Calculating...")
        assertThat(EtaCalculator.formatEta(45L)).isEqualTo("< 1 min")
        assertThat(EtaCalculator.formatEta(5_100L)).isEqualTo("1h 25m")
        assertThat(EtaCalculator.formatEta(3_600L)).isEqualTo("1h")
    }

    @Test
    fun `rolling window evicts oldest speed, reset clears history, and uses instantaneous fallback`() {
        val calc = EtaCalculator(windowSize = 2)
        calc.recordSpeed(Float.NaN)
        calc.recordSpeed(2f)
        calc.recordSpeed(6f)
        calc.recordSpeed(10f) // evicts 2f -> avg of 6f and 10f is 8f

        assertThat(calc.averageSpeedMps()).isWithin(0.01f).of(8f)
        assertThat(calc.estimateEtaSeconds(remainingDistanceMeters = 0.0)).isEqualTo(0L)

        calc.reset()
        assertThat(calc.averageSpeedMps()).isNull()
        assertThat(calc.estimateEtaSeconds(remainingDistanceMeters = 200.0, instantaneousSpeedMps = 10f))
            .isEqualTo(20L)
    }
}
