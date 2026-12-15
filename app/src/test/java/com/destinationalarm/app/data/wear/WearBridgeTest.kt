package com.destinationalarm.app.data.wear

import com.destinationalarm.app.domain.model.AppSettings
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.domain.wear.WearDataLayerGateway
import com.destinationalarm.shared.wear.WearContract
import com.destinationalarm.shared.wear.WearProtocolCodec
import com.destinationalarm.shared.wear.WearTripEventType
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Test

class WearBridgeTest {
    private class FakeWearGateway : WearDataLayerGateway {
        var connectedNodes = listOf("watch-node-1")
        var failFirstAttempts = 0
        val sentMessages = mutableListOf<Triple<String, String, ByteArray>>()
        val sentStates = mutableListOf<Triple<String, String, ByteArray>>()

        override suspend fun getConnectedCapableNodeIds(capability: String): List<String> = connectedNodes

        override suspend fun sendMessage(
            nodeId: String,
            path: String,
            data: ByteArray,
        ): Boolean {
            if (failFirstAttempts > 0) {
                failFirstAttempts--
                return false
            }
            sentMessages += Triple(nodeId, path, data)
            return true
        }

        override suspend fun putOngoingState(
            path: String,
            key: String,
            data: ByteArray,
        ): Boolean {
            sentStates += Triple(path, key, data)
            return true
        }
    }

    private fun settingsRepo(watchEnabled: Boolean = true): SettingsRepository =
        mockk(relaxed = true) {
            coEvery { settings } returns
                MutableStateFlow(AppSettings(wearWatchAlertEnabled = watchEnabled))
        }

    @Test
    fun `does nothing cleanly when no capable watch is connected`() =
        runTest {
            val gateway = FakeWearGateway().apply { connectedNodes = emptyList() }
            val bridge = PlayServicesWearBridge(gateway, settingsRepo(true))

            assertThat(bridge.isWatchConnected()).isFalse()
            val delivered =
                bridge.sendEventWithBackoffForTest(
                    tripId = 1L,
                    eventType = WearTripEventType.ARRIVED,
                    destinationName = "Farmgate",
                    remainingMeters = 120.0,
                    radiusMeters = 300,
                    etaSeconds = 0L,
                    isTracking = true,
                    retryDelaysMs = longArrayOf(0L, 1L),
                )

            assertThat(delivered).isFalse()
            assertThat(gateway.sentMessages).isEmpty()
            assertThat(gateway.sentStates).isEmpty()
        }

    @Test
    fun `respects Alert My Watch disabled setting even when watch connected`() =
        runTest {
            val gateway = FakeWearGateway()
            val bridge = PlayServicesWearBridge(gateway, settingsRepo(false))

            val delivered =
                bridge.sendEventWithBackoffForTest(
                    tripId = 2L,
                    eventType = WearTripEventType.APPROACHING,
                    destinationName = "Shahbagh",
                    remainingMeters = 520.0,
                    radiusMeters = 300,
                    etaSeconds = 30L,
                    isTracking = true,
                    retryDelaysMs = longArrayOf(0L, 1L),
                )

            assertThat(delivered).isFalse()
            assertThat(gateway.sentMessages).isEmpty()
            assertThat(gateway.sentStates).isEmpty()
        }

    @Test
    fun `retries transient message failures within short window then succeeds`() =
        runTest {
            val gateway = FakeWearGateway().apply { failFirstAttempts = 2 }
            val bridge = PlayServicesWearBridge(gateway, settingsRepo(true))

            val delivered =
                bridge.sendEventWithBackoffForTest(
                    tripId = 7L,
                    eventType = WearTripEventType.ARRIVED,
                    destinationName = "ফার্মগেট",
                    remainingMeters = 90.0,
                    radiusMeters = 200,
                    etaSeconds = 0L,
                    isTracking = true,
                    retryDelaysMs = longArrayOf(0L, 1L, 1L, 1L),
                )

            assertThat(delivered).isTrue()
            assertThat(gateway.sentMessages).hasSize(1)
            val decoded = WearProtocolCodec.decodeTripEvent(gateway.sentMessages.first().third)
            assertThat(decoded?.eventType).isEqualTo(WearTripEventType.ARRIVED)
            assertThat(decoded?.destinationName).isEqualTo("ফার্মগেট")
            assertThat(gateway.sentStates).hasSize(1)
            assertThat(gateway.sentStates.first().first).isEqualTo(WearContract.PATH_DATA_TRIP_STATE)
        }

    @Test
    fun `gives up silently after retry window expires without throwing`() =
        runTest {
            val gateway = FakeWearGateway().apply { failFirstAttempts = 100 }
            val bridge = PlayServicesWearBridge(gateway, settingsRepo(true))

            val delivered =
                bridge.sendEventWithBackoffForTest(
                    tripId = 8L,
                    eventType = WearTripEventType.TRIP_STARTED,
                    destinationName = "Uttara",
                    remainingMeters = 2500.0,
                    radiusMeters = 500,
                    etaSeconds = 300L,
                    isTracking = true,
                    retryDelaysMs = longArrayOf(0L, 1L, 1L),
                )

            assertThat(delivered).isFalse()
            assertThat(gateway.sentMessages).isEmpty()
        }
}
