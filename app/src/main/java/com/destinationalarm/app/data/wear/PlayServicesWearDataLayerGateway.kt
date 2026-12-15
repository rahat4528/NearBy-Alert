package com.destinationalarm.app.data.wear

import android.content.Context
import com.destinationalarm.app.domain.wear.WearDataLayerGateway
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlayServicesWearDataLayerGateway
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) : WearDataLayerGateway {
        private val capabilityClient by lazy { Wearable.getCapabilityClient(context) }
        private val messageClient by lazy { Wearable.getMessageClient(context) }
        private val dataClient by lazy { Wearable.getDataClient(context) }

        override suspend fun getConnectedCapableNodeIds(capability: String): List<String> =
            runCatching {
                val info =
                    capabilityClient.getCapability(
                        capability,
                        CapabilityClient.FILTER_REACHABLE,
                    ).await()
                info.nodes.map { it.id }
            }.getOrDefault(emptyList())

        override suspend fun sendMessage(
            nodeId: String,
            path: String,
            data: ByteArray,
        ): Boolean =
            runCatching {
                messageClient.sendMessage(nodeId, path, data).await()
                true
            }.getOrDefault(false)

        override suspend fun putOngoingState(
            path: String,
            key: String,
            data: ByteArray,
        ): Boolean =
            runCatching {
                val req =
                    PutDataMapRequest.create(path).apply {
                        dataMap.putByteArray(key, data)
                    }.asPutDataRequest().setUrgent()
                dataClient.putDataItem(req).await()
                true
            }.getOrDefault(false)
    }
