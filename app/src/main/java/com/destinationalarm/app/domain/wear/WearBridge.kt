package com.destinationalarm.app.domain.wear

interface WearDataLayerGateway {
    suspend fun getConnectedCapableNodeIds(capability: String): List<String>

    suspend fun sendMessage(
        nodeId: String,
        path: String,
        data: ByteArray,
    ): Boolean

    suspend fun putOngoingState(
        path: String,
        key: String,
        data: ByteArray,
    ): Boolean
}

interface WearBridge {
    suspend fun isWatchConnected(): Boolean

    fun notifyTripStarted(
        tripId: Long,
        destinationName: String,
        radiusMeters: Int,
    )

    fun notifyOngoingDistance(
        tripId: Long,
        destinationName: String,
        remainingMeters: Double,
        radiusMeters: Int,
        etaSeconds: Long?,
    )

    fun notifyApproaching(
        tripId: Long,
        destinationName: String,
        remainingMeters: Double,
        radiusMeters: Int,
        etaSeconds: Long?,
    )

    fun notifyArrived(
        tripId: Long,
        destinationName: String,
        remainingMeters: Double,
        radiusMeters: Int,
    )

    fun notifyTripCancelled(
        tripId: Long,
        destinationName: String,
    )
}
