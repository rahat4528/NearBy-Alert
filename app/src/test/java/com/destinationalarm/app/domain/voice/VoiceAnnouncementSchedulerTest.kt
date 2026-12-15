package com.destinationalarm.app.domain.voice

import com.destinationalarm.app.domain.tracking.TriggerEvent
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class VoiceAnnouncementSchedulerTest {
    private val scheduler = VoiceAnnouncementScheduler()
    private val thresholds = listOf(2_000, 1_000, 500, 200)

    @Test
    fun `speaks each crossed threshold once in order and fires final arrival voice once`() {
        var state = VoiceAnnouncementScheduler.SchedulerState(destinationId = 42L)

        // Far away -> nothing
        val r1 = scheduler.evaluate(true, 42L, 3_500.0, 200, thresholds, TriggerEvent.None, state)
        state = r1.updatedState
        assertThat(r1.command).isNull()

        // Crosses 1000m (actually jumps past 2000m & 1000m in one step -> announces closest 1000m)
        val r2 = scheduler.evaluate(true, 42L, 950.0, 200, thresholds, TriggerEvent.None, state)
        state = r2.updatedState
        assertThat(r2.command?.kind).isEqualTo(VoicePromptKind.THRESHOLD_APPROACHING)
        assertThat(r2.command?.crossedThresholdMeters).isEqualTo(1_000)

        // Subsequent fix still at 800m -> should NOT repeat 1000m or 2000m
        val r3 = scheduler.evaluate(true, 42L, 800.0, 200, thresholds, TriggerEvent.None, state)
        state = r3.updatedState
        assertThat(r3.command).isNull()

        // Crosses 500m -> speaks 500m threshold
        val r4 = scheduler.evaluate(true, 42L, 480.0, 200, thresholds, TriggerEvent.None, state)
        state = r4.updatedState
        assertThat(r4.command?.crossedThresholdMeters).isEqualTo(500)

        // Threshold equal to radius (200m) is skipped in favor of FinalAlarm arrival prompt
        val r5 =
            scheduler.evaluate(
                true,
                42L,
                150.0,
                200,
                thresholds,
                TriggerEvent.FinalAlarm(150.0),
                state,
            )
        state = r5.updatedState
        assertThat(r5.command?.kind).isEqualTo(VoicePromptKind.FINAL_ARRIVAL)

        // Repeated FinalAlarm must not speak again for same trip
        val r6 =
            scheduler.evaluate(
                true,
                42L,
                140.0,
                200,
                thresholds,
                TriggerEvent.FinalAlarm(140.0),
                state,
            )
        assertThat(r6.command).isNull()
    }

    @Test
    fun `resets spoken thresholds on new destination and respects disabled voice setting`() {
        val stateTrip1 =
            VoiceAnnouncementScheduler.SchedulerState(
                destinationId = 1L,
                spokenThresholds = setOf(2_000, 1_000, 500),
                finalArrivalAnnounced = true,
            )

        // Disabled -> emits nothing
        val disabled = scheduler.evaluate(false, 2L, 450.0, 200, thresholds, TriggerEvent.None, stateTrip1)
        assertThat(disabled.command).isNull()

        // New destination ID 2 with voice enabled resets previous state
        val newTrip = scheduler.evaluate(true, 2L, 450.0, 200, thresholds, TriggerEvent.None, stateTrip1)
        assertThat(newTrip.command?.crossedThresholdMeters).isEqualTo(500)
        assertThat(newTrip.updatedState.destinationId).isEqualTo(2L)
    }

    @Test
    fun `serializes and parses threshold settings cleanly`() {
        val raw = VoiceAnnouncementScheduler.serializeThresholds(listOf(500, 2_000, 500, 1_000))
        assertThat(raw).isEqualTo("2000,1000,500")
        assertThat(VoiceAnnouncementScheduler.parseThresholds(raw)).containsExactly(2_000, 1_000, 500).inOrder()
        assertThat(VoiceAnnouncementScheduler.parseThresholds("")).isEmpty()
    }
}
