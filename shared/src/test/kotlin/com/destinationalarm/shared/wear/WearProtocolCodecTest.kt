package com.destinationalarm.shared.wear

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class WearProtocolCodecTest {
    @Test
    fun `round trips trip event payloads including Bangla names and pipe characters`() {
        val original =
            WearTripEventPayload(
                eventId = "evt-101",
                tripId = 42L,
                eventType = WearTripEventType.ARRIVED,
                destinationName = "ফার্মগেট | Farmgate\\Stop",
                remainingMeters = 185.5,
                radiusMeters = 300,
                etaSeconds = 25L,
                sentAtEpochMs = 1_765_000_000_000L,
            )

        val encoded = WearProtocolCodec.encodeTripEvent(original)
        val decoded = WearProtocolCodec.decodeTripEvent(encoded)

        assertThat(decoded).isEqualTo(original)
    }

    @Test
    fun `round trips ongoing state and watch command payloads cleanly`() {
        val ongoing =
            WearOngoingStatePayload(
                tripId = 99L,
                isTracking = true,
                eventType = WearTripEventType.APPROACHING,
                destinationName = "উত্তরা হাউজ বিল্ডিং",
                remainingMeters = 490.0,
                radiusMeters = 500,
                etaSeconds = 40L,
                updatedAtEpochMs = 1_765_000_123_000L,
            )

        val decodedState =
            WearProtocolCodec.decodeOngoingState(WearProtocolCodec.encodeOngoingState(ongoing))
        assertThat(decodedState).isEqualTo(ongoing)

        val cmd =
            WearCommandPayload(
                commandId = "cmd-9",
                tripId = 99L,
                commandType = WearCommandType.STOP_ALARM,
                sentAtEpochMs = 1_765_000_130_000L,
            )
        val decodedCmd = WearProtocolCodec.decodeCommand(WearProtocolCodec.encodeCommand(cmd))
        assertThat(decodedCmd).isEqualTo(cmd)
    }

    @Test
    fun `rejects incompatible protocol versions or corrupt frames`() {
        val wrongVersion = "99|evt|1|ARRIVED|Stop|10.0|300||1000".toByteArray(Charsets.UTF_8)
        assertThat(WearProtocolCodec.decodeTripEvent(wrongVersion)).isNull()
        assertThat(WearProtocolCodec.decodeTripEvent("broken".toByteArray(Charsets.UTF_8))).isNull()
        assertThat(WearProtocolCodec.decodeCommand(wrongVersion)).isNull()
    }
}
