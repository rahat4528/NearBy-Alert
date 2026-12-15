package com.destinationalarm.wear

import android.content.Context
import android.content.Intent
import android.os.PowerManager
import com.destinationalarm.shared.wear.WearContract
import com.destinationalarm.shared.wear.WearProtocolCodec
import com.destinationalarm.shared.wear.WearTripEventType
import com.google.android.gms.wearable.CapabilityInfo
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService

class WearAlertListenerService : WearableListenerService() {
    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (!messageEvent.path.startsWith("/nearby/")) return
        val payload = WearProtocolCodec.decodeTripEvent(messageEvent.data) ?: return

        val accepted = WearStateStore.onIncomingTripEvent(this, payload)
        if (!accepted) return

        val (batPct, charging) = WearStateStore.readWatchBattery(this)
        val lowBattery = batPct <= 15 && !charging

        when (payload.eventType) {
            WearTripEventType.TRIP_STARTED -> {
                WearOngoingNotificationHelper.showOrUpdateTripNotification(
                    context = this,
                    destinationName = payload.destinationName,
                    remainingMeters = payload.remainingMeters,
                    eventType = payload.eventType,
                )
            }
            WearTripEventType.APPROACHING -> {
                acquireBriefWakeLock()
                WearHapticController.vibrateApproaching(this, lowBattery)
                WearOngoingNotificationHelper.showOrUpdateTripNotification(
                    context = this,
                    destinationName = payload.destinationName,
                    remainingMeters = payload.remainingMeters,
                    eventType = payload.eventType,
                )
            }
            WearTripEventType.ARRIVED -> {
                acquireBriefWakeLock()
                WearHapticController.startArrivedEscalatingVibration(this, lowBattery)
                WearOngoingNotificationHelper.showOrUpdateTripNotification(
                    context = this,
                    destinationName = payload.destinationName,
                    remainingMeters = payload.remainingMeters,
                    eventType = payload.eventType,
                )
                runCatching {
                    startActivity(
                        Intent(this, WearMainActivity::class.java).apply {
                            flags =
                                Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP
                        },
                    )
                }
            }
            WearTripEventType.TRIP_CANCELLED -> {
                WearHapticController.stopHaptics(this)
                WearOngoingNotificationHelper.cancelTripNotification(this)
            }
        }
    }

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        for (event in dataEvents) {
            if (event.type == DataEvent.TYPE_CHANGED &&
                event.dataItem.uri.path == WearContract.PATH_DATA_TRIP_STATE
            ) {
                val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                val rawBytes = dataMap.getByteArray(WearContract.KEY_STATE_PAYLOAD) ?: continue
                val statePayload = WearProtocolCodec.decodeOngoingState(rawBytes) ?: continue
                WearStateStore.onOngoingDataUpdated(this, statePayload)
                WearOngoingNotificationHelper.showOrUpdateTripNotification(
                    context = this,
                    destinationName = statePayload.destinationName,
                    remainingMeters = statePayload.remainingMeters,
                    eventType = statePayload.eventType,
                )
            }
        }
    }

    override fun onCapabilityChanged(capabilityInfo: CapabilityInfo) {
        if (capabilityInfo.name == WearContract.CAPABILITY_PHONE_APP) {
            WearStateStore.updatePhoneConnectivity(capabilityInfo.nodes.isNotEmpty())
        }
    }

    private fun acquireBriefWakeLock() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "NearByWear::AlertWakeLock")
                .acquire(5_000L)
        }
    }
}
