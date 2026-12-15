package com.destinationalarm.app.domain.tracking

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AdaptiveLocationPolicyTest {
    @Test
    fun `uses relaxed interval when more than 10 km away`() {
        val spec =
            AdaptiveLocationPolicy.specForDistance(
                remainingDistanceMeters = 25_000.0,
                radiusMeters = 500,
            )
        assertThat(spec.tier).isEqualTo(LocationPriorityTier.FAR_RELAXED)
        assertThat(spec.intervalMs).isEqualTo(30_000L)
        assertThat(spec.useHighAccuracy).isFalse()
    }

    @Test
    fun `uses balanced 10s interval between 2 km and 10 km`() {
        val spec =
            AdaptiveLocationPolicy.specForDistance(
                remainingDistanceMeters = 5_500.0,
                radiusMeters = 500,
            )
        assertThat(spec.tier).isEqualTo(LocationPriorityTier.MID_BALANCED)
        assertThat(spec.intervalMs).isEqualTo(10_000L)
        assertThat(spec.useHighAccuracy).isFalse()
    }

    @Test
    fun `switches to high accuracy 1-2s interval within 2 km`() {
        val spec =
            AdaptiveLocationPolicy.specForDistance(
                remainingDistanceMeters = 1_800.0,
                radiusMeters = 300,
            )
        assertThat(spec.tier).isEqualTo(LocationPriorityTier.NEAR_HIGH_ACCURACY)
        assertThat(spec.intervalMs).isIn(1_000L..2_000L)
        assertThat(spec.useHighAccuracy).isTrue()
    }
}
