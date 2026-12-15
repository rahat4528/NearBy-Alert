package com.destinationalarm.shared.wear

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class WearEventDeduplicatorTest {
    private fun event(
        id: String,
        tripId: Long,
        type: WearTripEventType,
    ) = WearTripEventPayload(
        eventId = id,
        tripId = tripId,
        eventType = type,
        destinationName = "Farmgate",
        remainingMeters = 250.0,
        radiusMeters = 300,
        sentAtEpochMs = 1_000L,
    )

    @Test
    fun `rejects duplicate eventIds and duplicate phase alerts within same trip`() {
        val dedup = WearEventDeduplicator()

        assertThat(dedup.shouldProcess(event("e1", 10L, WearTripEventType.TRIP_STARTED))).isTrue()
        assertThat(dedup.shouldProcess(event("e1", 10L, WearTripEventType.TRIP_STARTED))).isFalse()
        assertThat(dedup.shouldProcess(event("e2", 10L, WearTripEventType.APPROACHING))).isTrue()
        assertThat(dedup.shouldProcess(event("e3", 10L, WearTripEventType.APPROACHING))).isFalse()
        assertThat(dedup.shouldProcess(event("e4", 10L, WearTripEventType.ARRIVED))).isTrue()
        assertThat(dedup.shouldProcess(event("e5", 10L, WearTripEventType.ARRIVED))).isFalse()
        // Stale TRIP_STARTED arriving out-of-order after ARRIVED is dropped
        assertThat(dedup.shouldProcess(event("e6", 10L, WearTripEventType.TRIP_STARTED))).isFalse()
    }

    @Test
    fun `accepts new trip events after tripId advances`() {
        val dedup = WearEventDeduplicator()

        assertThat(dedup.shouldProcess(event("e1", 10L, WearTripEventType.ARRIVED))).isTrue()
        assertThat(dedup.shouldProcess(event("e2", 11L, WearTripEventType.TRIP_STARTED))).isTrue()
        assertThat(dedup.shouldProcess(event("e3", 11L, WearTripEventType.ARRIVED))).isTrue()
    }
}
