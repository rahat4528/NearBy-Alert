package com.destinationalarm.shared.wear

/**
 * Dependency-free, UTF-8 byte codec for Wearable Data Layer messages and DataItems.
 * Escapes field delimiters so Bangla/English destination names round-trip losslessly.
 */
object WearProtocolCodec {
    private const val DELIMITER = '|'
    private const val ESCAPE = '\\'

    fun encodeTripEvent(payload: WearTripEventPayload): ByteArray {
        val fields =
            listOf(
                payload.protocolVersion.toString(),
                payload.eventId,
                payload.tripId.toString(),
                payload.eventType.name,
                payload.destinationName,
                payload.remainingMeters.toString(),
                payload.radiusMeters.toString(),
                payload.etaSeconds?.toString() ?: "",
                payload.sentAtEpochMs.toString(),
            )
        return joinEscaped(fields).toByteArray(Charsets.UTF_8)
    }

    fun decodeTripEvent(bytes: ByteArray): WearTripEventPayload? {
        val parts = splitEscaped(bytes.toString(Charsets.UTF_8))
        if (parts.size < 9) return null
        val version = parts[0].toIntOrNull() ?: return null
        if (version != WearContract.PROTOCOL_VERSION) return null
        val eventId = parts[1].takeIf { it.isNotBlank() } ?: return null
        val tripId = parts[2].toLongOrNull() ?: return null
        val type = runCatching { WearTripEventType.valueOf(parts[3]) }.getOrNull() ?: return null
        val destName = parts[4]
        val remaining = parts[5].toDoubleOrNull() ?: return null
        val radius = parts[6].toIntOrNull() ?: return null
        val eta = parts[7].takeIf { it.isNotEmpty() }?.toLongOrNull()
        val sentAt = parts[8].toLongOrNull() ?: return null

        return WearTripEventPayload(
            protocolVersion = version,
            eventId = eventId,
            tripId = tripId,
            eventType = type,
            destinationName = destName,
            remainingMeters = remaining,
            radiusMeters = radius,
            etaSeconds = eta,
            sentAtEpochMs = sentAt,
        )
    }

    fun encodeOngoingState(payload: WearOngoingStatePayload): ByteArray {
        val fields =
            listOf(
                payload.protocolVersion.toString(),
                payload.tripId.toString(),
                payload.isTracking.toString(),
                payload.eventType.name,
                payload.destinationName,
                payload.remainingMeters?.toString() ?: "",
                payload.radiusMeters.toString(),
                payload.etaSeconds?.toString() ?: "",
                payload.updatedAtEpochMs.toString(),
            )
        return joinEscaped(fields).toByteArray(Charsets.UTF_8)
    }

    fun decodeOngoingState(bytes: ByteArray): WearOngoingStatePayload? {
        val parts = splitEscaped(bytes.toString(Charsets.UTF_8))
        if (parts.size < 9) return null
        val version = parts[0].toIntOrNull() ?: return null
        if (version != WearContract.PROTOCOL_VERSION) return null
        val tripId = parts[1].toLongOrNull() ?: return null
        val isTracking = parts[2].toBooleanStrictOrNull() ?: return null
        val type = runCatching { WearTripEventType.valueOf(parts[3]) }.getOrNull() ?: return null
        val destName = parts[4]
        val remaining = parts[5].takeIf { it.isNotEmpty() }?.toDoubleOrNull()
        val radius = parts[6].toIntOrNull() ?: return null
        val eta = parts[7].takeIf { it.isNotEmpty() }?.toLongOrNull()
        val updatedAt = parts[8].toLongOrNull() ?: return null

        return WearOngoingStatePayload(
            protocolVersion = version,
            tripId = tripId,
            isTracking = isTracking,
            eventType = type,
            destinationName = destName,
            remainingMeters = remaining,
            radiusMeters = radius,
            etaSeconds = eta,
            updatedAtEpochMs = updatedAt,
        )
    }

    fun encodeCommand(payload: WearCommandPayload): ByteArray {
        val fields =
            listOf(
                payload.protocolVersion.toString(),
                payload.commandId,
                payload.tripId.toString(),
                payload.commandType.name,
                payload.sentAtEpochMs.toString(),
            )
        return joinEscaped(fields).toByteArray(Charsets.UTF_8)
    }

    fun decodeCommand(bytes: ByteArray): WearCommandPayload? {
        val parts = splitEscaped(bytes.toString(Charsets.UTF_8))
        if (parts.size < 5) return null
        val version = parts[0].toIntOrNull() ?: return null
        if (version != WearContract.PROTOCOL_VERSION) return null
        val cmdId = parts[1].takeIf { it.isNotBlank() } ?: return null
        val tripId = parts[2].toLongOrNull() ?: return null
        val type = runCatching { WearCommandType.valueOf(parts[3]) }.getOrNull() ?: return null
        val sentAt = parts[4].toLongOrNull() ?: return null

        return WearCommandPayload(
            protocolVersion = version,
            commandId = cmdId,
            tripId = tripId,
            commandType = type,
            sentAtEpochMs = sentAt,
        )
    }

    private fun joinEscaped(fields: List<String>): String =
        fields.joinToString(DELIMITER.toString()) { raw ->
            buildString(raw.length) {
                for (ch in raw) {
                    if (ch == ESCAPE || ch == DELIMITER) {
                        append(ESCAPE)
                    }
                    append(ch)
                }
            }
        }

    private fun splitEscaped(encoded: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var escaping = false
        for (ch in encoded) {
            if (escaping) {
                current.append(ch)
                escaping = false
            } else if (ch == ESCAPE) {
                escaping = true
            } else if (ch == DELIMITER) {
                result += current.toString()
                current.setLength(0)
            } else {
                current.append(ch)
            }
        }
        result += current.toString()
        return result
    }
}
