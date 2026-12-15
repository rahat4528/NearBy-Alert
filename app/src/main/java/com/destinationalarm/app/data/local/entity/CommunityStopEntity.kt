package com.destinationalarm.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.destinationalarm.app.domain.community.CommunityStop
import com.destinationalarm.app.domain.community.CommunityStopStatus
import com.destinationalarm.app.domain.community.PendingActionType
import com.destinationalarm.app.domain.community.PendingSyncAction
import com.destinationalarm.app.domain.community.StopReportReason

@Entity(
    tableName = "community_stops",
    indices = [
        Index(value = ["status"]),
        Index(value = ["nameEn"]),
        Index(value = ["nameBn"]),
    ],
)
data class CommunityStopEntity(
    @PrimaryKey val id: String,
    val nameBn: String,
    val nameEn: String,
    val latitude: Double,
    val longitude: Double,
    val status: String,
    val confirmCount: Int,
    val reportCount: Int,
    val updatedAtIso: String,
    val isPendingLocalAction: Boolean,
    val userVote: Int,
    val reportedByMe: Boolean,
    val cachedAtMs: Long,
) {
    fun toDomain(): CommunityStop =
        CommunityStop(
            id = id,
            nameBn = nameBn,
            nameEn = nameEn,
            latitude = latitude,
            longitude = longitude,
            status = CommunityStopStatus.fromRemote(status),
            confirmCount = confirmCount,
            reportCount = reportCount,
            updatedAtIso = updatedAtIso,
            isPendingLocalAction = isPendingLocalAction,
            userVote = userVote,
            reportedByMe = reportedByMe,
        )

    companion object {
        fun fromDomain(
            stop: CommunityStop,
            cachedAtMs: Long,
        ): CommunityStopEntity =
            CommunityStopEntity(
                id = stop.id,
                nameBn = stop.nameBn,
                nameEn = stop.nameEn,
                latitude = stop.latitude,
                longitude = stop.longitude,
                status = stop.status.name,
                confirmCount = stop.confirmCount,
                reportCount = stop.reportCount,
                updatedAtIso = stop.updatedAtIso,
                isPendingLocalAction = stop.isPendingLocalAction,
                userVote = stop.userVote,
                reportedByMe = stop.reportedByMe,
                cachedAtMs = cachedAtMs,
            )
    }
}

@Entity(
    tableName = "pending_stop_actions",
    indices = [Index(value = ["nextRetryAtMs"])],
)
data class PendingStopActionEntity(
    @PrimaryKey(autoGenerate = true) val localId: Long = 0L,
    val actionType: String,
    val stopId: String,
    val nameBn: String = "",
    val nameEn: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val vote: Int = 0,
    val reportReason: String? = null,
    val attemptCount: Int = 0,
    val nextRetryAtMs: Long = 0L,
    val createdAtMs: Long = 0L,
) {
    fun toDomain(): PendingSyncAction =
        PendingSyncAction(
            localId = localId,
            actionType =
                runCatching { PendingActionType.valueOf(actionType) }
                    .getOrDefault(PendingActionType.CONFIRM),
            stopId = stopId,
            nameBn = nameBn,
            nameEn = nameEn,
            latitude = latitude,
            longitude = longitude,
            vote = vote,
            reportReason =
                reportReason?.let { raw ->
                    StopReportReason.entries.firstOrNull { it.name == raw || it.wireValue == raw }
                },
            attemptCount = attemptCount,
            nextRetryAtMs = nextRetryAtMs,
            createdAtMs = createdAtMs,
        )

    companion object {
        fun fromDomain(action: PendingSyncAction): PendingStopActionEntity =
            PendingStopActionEntity(
                localId = action.localId,
                actionType = action.actionType.name,
                stopId = action.stopId,
                nameBn = action.nameBn,
                nameEn = action.nameEn,
                latitude = action.latitude,
                longitude = action.longitude,
                vote = action.vote,
                reportReason = action.reportReason?.name,
                attemptCount = action.attemptCount,
                nextRetryAtMs = action.nextRetryAtMs,
                createdAtMs = action.createdAtMs,
            )
    }
}

@Entity(tableName = "sync_regions")
data class SyncRegionEntity(
    @PrimaryKey val regionKey: String,
    val minLat: Double,
    val minLng: Double,
    val maxLat: Double,
    val maxLng: Double,
    val lastSyncedAtMs: Long,
    val lastUpdatedAtIso: String,
)
