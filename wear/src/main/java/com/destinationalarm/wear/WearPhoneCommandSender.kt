package com.destinationalarm.wear

import android.content.Context
import com.destinationalarm.shared.wear.WearCommandPayload
import com.destinationalarm.shared.wear.WearCommandType
import com.destinationalarm.shared.wear.WearContract
import com.destinationalarm.shared.wear.WearProtocolCodec
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID

object WearPhoneCommandSender {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun sendCommand(
        context: Context,
        tripId: Long,
        commandType: WearCommandType,
    ) {
        scope.launch {
            val payload =
                WearProtocolCodec.encodeCommand(
                    WearCommandPayload(
                        commandId = UUID.randomUUID().toString(),
                        tripId = tripId,
                        commandType = commandType,
                        sentAtEpochMs = System.currentTimeMillis(),
                    ),
                )

            val capClient = Wearable.getCapabilityClient(context)
            val msgClient = Wearable.getMessageClient(context)
            val retryDelays = longArrayOf(0L, 350L, 700L)

            for (waitMs in retryDelays) {
                if (waitMs > 0L) delay(waitMs)
                val delivered =
                    runCatching {
                        val info =
                            capClient.getCapability(
                                WearContract.CAPABILITY_PHONE_APP,
                                CapabilityClient.FILTER_REACHABLE,
                            ).await()
                        val nodes = info.nodes
                        if (nodes.isEmpty()) {
                            false
                        } else {
                            nodes.forEach { node ->
                                msgClient.sendMessage(node.id, commandType.path, payload).await()
                            }
                            true
                        }
                    }.getOrDefault(false)

                if (delivered) {
                    WearStateStore.updatePhoneConnectivity(true)
                    WearStateStore.showTransientWarning(null)
                    return@launch
                }
            }

            WearStateStore.updatePhoneConnectivity(false)
            WearStateStore.showTransientWarning(context.getString(R.string.wear_phone_unreachable))
        }
    }
}
