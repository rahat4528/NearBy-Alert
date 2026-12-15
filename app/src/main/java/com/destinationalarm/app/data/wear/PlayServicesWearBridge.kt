package com.destinationalarm.app.data.wear

import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.domain.wear.WearBridge
import com.destinationalarm.app.domain.wear.WearDataLayerGateway
import com.destinationalarm.shared.wear.WearContract
import com.destinationalarm.shared.wear.WearOngoingStatePayload
import com.destinationalarm.shared.wear.WearProtocolCodec
import com.destinationalarm.shared.wear.WearTripEventPayload
import com.destinationalarm.shared.wear.WearTripEventType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Optional Wear OS bridge backed by Play Services Wearable Data Layer.
 *
 * All dispatches run asynchronously with a short backoff retry window and silently
 * give up if no capable watch is paired or Bluetooth drops — ensuring the phone alarm
 * is never delayed or coupled to watch connectivity.
 */
@Singleton
class PlayServicesWearBridge
    @Inject
    constructor(
        private val gateway: WearDataLayerGateway,
        private val settingsRepository: SettingsRepository,
    ) : WearBridge {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        @Volatile
        private var lastOngoingSyncMs: Long = 0L

        override suspend fun isWatchConnected(): Boolean =
            gateway.getConnectedCapableNodeIds(WearContract.CAPABILITY_WEAR_APP).isNotEmpty()

        override fun notifyTripStarted(
            tripId: Long,
            destinationName: String,
            radiusMeters: Int,
        ) {
            dispatchEventAndState(
                tripId = tripId,
                eventType = WearTripEventType.TRIP_STARTED,
                destinationName = destinationName,
                remainingMeters = radiusMeters.toDouble(),
                radiusMeters = radiusMeters,
                etaSeconds = null,
                isTracking = true,
            )
        }

        override fun notifyOngoingDistance(
            tripId: Long,
            destinationName: String,
            remainingMeters: Double,
            radiusMeters: Int,
            etaSeconds: Long?,
        ) {
            val now = System.currentTimeMillis()
            if (now - lastOngoingSyncMs < ONGOING_DATA_THROTTLE_MS) return
            lastOngoingSyncMs = now

            scope.launch {
                if (!shouldDispatchToWatch()) return@launch
                val encodedState =
                    WearProtocolCodec.encodeOngoingState(
                        WearOngoingStatePayload(
                            tripId = tripId,
                            isTracking = true,
                            eventType = WearTripEventType.TRIP_STARTED,
                            destinationName = destinationName,
                            remainingMeters = remainingMeters,
                            radiusMeters = radiusMeters,
                            etaSeconds = etaSeconds,
                            updatedAtEpochMs = System.currentTimeMillis(),
                        ),
                    )
                gateway.putOngoingState(
                    path = WearContract.PATH_DATA_TRIP_STATE,
                    key = WearContract.KEY_STATE_PAYLOAD,
                    data = encodedState,
                )
            }
        }

        override fun notifyApproaching(
            tripId: Long,
            destinationName: String,
            remainingMeters: Double,
            radiusMeters: Int,
            etaSeconds: Long?,
        ) {
            dispatchEventAndState(
                tripId = tripId,
                eventType = WearTripEventType.APPROACHING,
                destinationName = destinationName,
                remainingMeters = remainingMeters,
                radiusMeters = radiusMeters,
                etaSeconds = etaSeconds,
                isTracking = true,
            )
        }

        override fun notifyArrived(
            tripId: Long,
            destinationName: String,
            remainingMeters: Double,
            radiusMeters: Int,
        ) {
            dispatchEventAndState(
                tripId = tripId,
                eventType = WearTripEventType.ARRIVED,
                destinationName = destinationName,
                remainingMeters = remainingMeters,
                radiusMeters = radiusMeters,
                etaSeconds = 0L,
                isTracking = true,
            )
        }

        override fun notifyTripCancelled(
            tripId: Long,
            destinationName: String,
        ) {
            dispatchEventAndState(
                tripId = tripId,
                eventType = WearTripEventType.TRIP_CANCELLED,
                destinationName = destinationName,
                remainingMeters = 0.0,
                radiusMeters = 0,
                etaSeconds = null,
                isTracking = false,
            )
        }

        internal suspend fun sendEventWithBackoffForTest(
            tripId: Long,
            eventType: WearTripEventType,
            destinationName: String,
            remainingMeters: Double,
            radiusMeters: Int,
            etaSeconds: Long?,
            isTracking: Boolean,
            retryDelaysMs: LongArray = RETRY_DELAYS_MS,
        ): Boolean {
            if (!settingsRepository.settings.first().wearWatchAlertEnabled) return false
            val nodes = gateway.getConnectedCapableNodeIds(WearContract.CAPABILITY_WEAR_APP)
            if (nodes.isEmpty()) return false

            val now = System.currentTimeMillis()
            val payload =
                WearProtocolCodec.encodeTripEvent(
                    WearTripEventPayload(
                        eventId = UUID.randomUUID().toString(),
                        tripId = tripId,
                        eventType = eventType,
                        destinationName = destinationName,
                        remainingMeters = remainingMeters,
                        radiusMeters = radiusMeters,
                        etaSeconds = etaSeconds,
                        sentAtEpochMs = now,
                    ),
                )

            val ongoingPayload =
                WearProtocolCodec.encodeOngoingState(
                    WearOngoingStatePayload(
                        tripId = tripId,
                        isTracking = isTracking,
                        eventType = eventType,
                        destinationName = destinationName,
                        remainingMeters = remainingMeters,
                        radiusMeters = radiusMeters,
                        etaSeconds = etaSeconds,
                        updatedAtEpochMs = now,
                    ),
                )
            gateway.putOngoingState(
                path = WearContract.PATH_DATA_TRIP_STATE,
                key = WearContract.KEY_STATE_PAYLOAD,
                data = ongoingPayload,
            )

            var anyDelivered = false
            for (waitMs in retryDelaysMs) {
                if (waitMs > 0L) delay(waitMs)
                for (nodeId in nodes) {
                    if (gateway.sendMessage(nodeId, eventType.path, payload)) {
                        anyDelivered = true
                    }
                }
                if (anyDelivered) return true
            }
            return false
        }

        private fun dispatchEventAndState(
            tripId: Long,
            eventType: WearTripEventType,
            destinationName: String,
            remainingMeters: Double,
            radiusMeters: Int,
            etaSeconds: Long?,
            isTracking: Boolean,
        ) {
            scope.launch {
                runCatching {
                    sendEventWithBackoffForTest(
                        tripId = tripId,
                        eventType = eventType,
                        destinationName = destinationName,
                        remainingMeters = remainingMeters,
                        radiusMeters = radiusMeters,
                        etaSeconds = etaSeconds,
                        isTracking = isTracking,
                    )
                }
            }
        }

        private suspend fun shouldDispatchToWatch(): Boolean {
            if (!settingsRepository.settings.first().wearWatchAlertEnabled) return false
            return isWatchConnected()
        }

        companion object {
            private const val ONGOING_DATA_THROTTLE_MS = 5_000L
            private val RETRY_DELAYS_MS = longArrayOf(0L, 400L, 800L, 1_600L)
        }
    }
