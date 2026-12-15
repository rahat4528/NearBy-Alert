package com.destinationalarm.shared.wear

object WearContract {
    const val PROTOCOL_VERSION = 1

    const val CAPABILITY_WEAR_APP = "nearby_alert_wear_companion"
    const val CAPABILITY_PHONE_APP = "nearby_alert_phone_host"

    // Phone -> Watch message paths
    const val PATH_EVENT_TRIP_STARTED = "/nearby/v1/event/trip_started"
    const val PATH_EVENT_APPROACHING = "/nearby/v1/event/approaching"
    const val PATH_EVENT_ARRIVED = "/nearby/v1/event/arrived"
    const val PATH_EVENT_TRIP_CANCELLED = "/nearby/v1/event/trip_cancelled"

    // Phone -> Watch ongoing state DataItem path & keys
    const val PATH_DATA_TRIP_STATE = "/nearby/v1/data/trip_state"
    const val KEY_STATE_PAYLOAD = "payload"

    // Watch -> Phone command paths
    const val PATH_COMMAND_STOP = "/nearby/v1/cmd/stop"
    const val PATH_COMMAND_SNOOZE = "/nearby/v1/cmd/snooze"
}

enum class WearTripEventType(val path: String) {
    TRIP_STARTED(WearContract.PATH_EVENT_TRIP_STARTED),
    APPROACHING(WearContract.PATH_EVENT_APPROACHING),
    ARRIVED(WearContract.PATH_EVENT_ARRIVED),
    TRIP_CANCELLED(WearContract.PATH_EVENT_TRIP_CANCELLED),
    ;

    companion object {
        fun fromPath(path: String): WearTripEventType? = entries.firstOrNull { it.path == path }
    }
}

enum class WearCommandType(val path: String) {
    STOP_ALARM(WearContract.PATH_COMMAND_STOP),
    SNOOZE_1M(WearContract.PATH_COMMAND_SNOOZE),
    ;

    companion object {
        fun fromPath(path: String): WearCommandType? = entries.firstOrNull { it.path == path }
    }
}

data class WearTripEventPayload(
    val protocolVersion: Int = WearContract.PROTOCOL_VERSION,
    val eventId: String,
    val tripId: Long,
    val eventType: WearTripEventType,
    val destinationName: String,
    val remainingMeters: Double,
    val radiusMeters: Int,
    val etaSeconds: Long? = null,
    val sentAtEpochMs: Long,
)

data class WearOngoingStatePayload(
    val protocolVersion: Int = WearContract.PROTOCOL_VERSION,
    val tripId: Long,
    val isTracking: Boolean,
    val eventType: WearTripEventType,
    val destinationName: String,
    val remainingMeters: Double?,
    val radiusMeters: Int,
    val etaSeconds: Long?,
    val updatedAtEpochMs: Long,
)

data class WearCommandPayload(
    val protocolVersion: Int = WearContract.PROTOCOL_VERSION,
    val commandId: String,
    val tripId: Long,
    val commandType: WearCommandType,
    val sentAtEpochMs: Long,
)
