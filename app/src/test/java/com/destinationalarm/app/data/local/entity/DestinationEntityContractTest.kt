package com.destinationalarm.app.data.local.entity

import com.destinationalarm.app.domain.alarm.AlarmEscalationPolicy
import com.destinationalarm.app.domain.model.AppSettings
import com.destinationalarm.app.domain.model.Destination
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DestinationEntityContractTest {
    @Test
    fun `DestinationEntity preserves all fields across domain round-trip`() {
        val domain =
            Destination(
                id = 42L,
                name = "Farmgate",
                address = "Farmgate, Dhaka",
                latitude = 23.7561,
                longitude = 90.3872,
                radiusMeters = 300,
                isFavorite = true,
                favoriteLabel = "Office",
                isActiveAlarm = true,
                lastUsedAt = 1_700_000_000_000L,
                createdAt = 1_699_000_000_000L,
            )

        val entity = DestinationEntity.fromDomain(domain)
        val roundTripped = entity.toDomain()

        assertThat(roundTripped).isEqualTo(domain)
    }

    @Test
    fun `default AppSettings and escalation policy keep 5s max optional ramp`() {
        val defaults = AppSettings()
        assertThat(defaults.gradualVolumeIncrease).isTrue()
        assertThat(AlarmEscalationPolicy.RAMP_DURATION_SECONDS).isAtMost(5L)

        val noRamp =
            AlarmEscalationPolicy.evaluate(
                elapsedSeconds = 0L,
                targetVolumePercent = defaults.alarmVolumePercent,
                gradualIncrease = false,
                configuredVibration = defaults.vibrationPattern,
            )
        assertThat(noRamp.volumeScalar).isWithin(0.001f).of(defaults.alarmVolumePercent / 100f)
    }
}
