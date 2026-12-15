package com.destinationalarm.app.data.remote.supabase

import com.destinationalarm.app.domain.community.BoundingBox
import com.destinationalarm.app.domain.community.CommunityStop
import com.destinationalarm.app.domain.community.StopReportReason

class SupabaseHttpException(
    val statusCode: Int,
    override val message: String,
    val isDuplicateError: Boolean = false,
    val isPermanentRejection: Boolean = false,
) : Exception(message)

interface SupabaseStopService {
    fun isConfigured(): Boolean

    suspend fun fetchStopsInBbox(
        bbox: BoundingBox,
        sinceUpdatedAtIso: String?,
        includePending: Boolean,
    ): Result<List<CommunityStop>>

    suspend fun submitStop(
        nameBn: String,
        nameEn: String,
        latitude: Double,
        longitude: Double,
    ): Result<CommunityStop>

    suspend fun upsertConfirmation(
        stopId: String,
        vote: Int,
    ): Result<Unit>

    suspend fun submitReport(
        stopId: String,
        reason: StopReportReason,
    ): Result<Unit>

    suspend fun fetchContributionCount(): Result<Int>
}
