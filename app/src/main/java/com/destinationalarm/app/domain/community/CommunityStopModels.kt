package com.destinationalarm.app.domain.community

import kotlin.math.cos

enum class CommunityStopStatus {
    PENDING,
    APPROVED,
    HIDDEN,
    ;

    companion object {
        fun fromRemote(raw: String): CommunityStopStatus =
            when (raw.trim().lowercase()) {
                "approved" -> APPROVED
                "hidden" -> HIDDEN
                else -> PENDING
            }
    }
}

enum class StopReportReason(val wireValue: String) {
    DUPLICATE("duplicate"),
    WRONG_LOCATION("wrong_location"),
    WRONG_NAME("wrong_name"),
    DOES_NOT_EXIST("does_not_exist"),
    SPAM("spam"),
}

data class CommunityStop(
    val id: String,
    val nameBn: String,
    val nameEn: String,
    val latitude: Double,
    val longitude: Double,
    val status: CommunityStopStatus = CommunityStopStatus.PENDING,
    val confirmCount: Int = 0,
    val reportCount: Int = 0,
    val updatedAtIso: String = "",
    val isPendingLocalAction: Boolean = false,
    val userVote: Int = 0,
    val reportedByMe: Boolean = false,
) {
    fun displayName(preferBangla: Boolean): String {
        val primary = if (preferBangla) nameBn.ifBlank { nameEn } else nameEn.ifBlank { nameBn }
        val secondary = if (preferBangla) nameEn else nameBn
        return if (secondary.isNotBlank() && !primary.equals(secondary, ignoreCase = true)) {
            "$primary ($secondary)"
        } else {
            primary
        }
    }
}

data class BoundingBox(
    val minLat: Double,
    val minLng: Double,
    val maxLat: Double,
    val maxLng: Double,
) {
    fun contains(
        lat: Double,
        lng: Double,
    ): Boolean = lat in minLat..maxLat && lng in minLng..maxLng

    fun overlaps(other: BoundingBox): Boolean =
        minLat <= other.maxLat &&
            maxLat >= other.minLat &&
            minLng <= other.maxLng &&
            maxLng >= other.minLng

    fun quantizedKey(): String =
        buildString {
            append("%.2f".format(java.util.Locale.US, minLat)).append(',')
            append("%.2f".format(java.util.Locale.US, minLng)).append(',')
            append("%.2f".format(java.util.Locale.US, maxLat)).append(',')
            append("%.2f".format(java.util.Locale.US, maxLng))
        }

    companion object {
        fun around(
            lat: Double,
            lng: Double,
            radiusMeters: Double = 5_000.0,
        ): BoundingBox {
            val safeRadius = radiusMeters.coerceIn(500.0, 50_000.0)
            val latDelta = safeRadius / 111_320.0
            val cosLat = cos(Math.toRadians(lat)).coerceAtLeast(0.1)
            val lngDelta = safeRadius / (111_320.0 * cosLat)
            val clampedMinLat = (lat - latDelta).coerceIn(-89.9, 89.9)
            val clampedMaxLat = (lat + latDelta).coerceIn(-89.9, 89.9)
            val clampedMinLng = (lng - lngDelta).coerceIn(-180.0, 180.0)
            val clampedMaxLng = (lng + lngDelta).coerceIn(-180.0, 180.0)
            return BoundingBox(
                minLat = clampedMinLat,
                minLng = clampedMinLng,
                maxLat = clampedMaxLat,
                maxLng = clampedMaxLng,
            )
        }
    }
}

enum class PendingActionType {
    SUGGEST,
    CONFIRM,
    REPORT,
}

data class PendingSyncAction(
    val localId: Long = 0L,
    val actionType: PendingActionType,
    val stopId: String,
    val nameBn: String = "",
    val nameEn: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val vote: Int = 0,
    val reportReason: StopReportReason? = null,
    val attemptCount: Int = 0,
    val nextRetryAtMs: Long = 0L,
    val createdAtMs: Long = 0L,
)

data class DuplicateCheckResult(
    val isDuplicate: Boolean,
    val conflictingStop: CommunityStop? = null,
    val distanceMeters: Double? = null,
    val nameSimilarity: Double = 0.0,
)

data class StopSyncResult(
    val syncedFromNetwork: Boolean,
    val stopsUpdated: Int,
    val pendingActionsFlushed: Int,
    val skippedReason: String? = null,
)

sealed interface StopActionResult {
    data class Success(val stop: CommunityStop) : StopActionResult

    data class QueuedOffline(
        val localStop: CommunityStop? = null,
        val reason: String,
    ) : StopActionResult

    data class RejectedDuplicate(val check: DuplicateCheckResult) : StopActionResult

    data class Failed(val message: String) : StopActionResult
}
