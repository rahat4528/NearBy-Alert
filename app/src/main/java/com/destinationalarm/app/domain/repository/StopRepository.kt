package com.destinationalarm.app.domain.repository

import com.destinationalarm.app.domain.community.CommunityStop
import com.destinationalarm.app.domain.community.StopActionResult
import com.destinationalarm.app.domain.community.StopReportReason
import com.destinationalarm.app.domain.community.StopSyncResult
import com.destinationalarm.app.domain.model.GeoPoint
import kotlinx.coroutines.flow.Flow

interface StopRepository {
    fun observeCachedStops(): Flow<List<CommunityStop>>

    suspend fun searchCachedStops(query: String): List<CommunityStop>

    suspend fun getCachedStopById(stopId: String): CommunityStop?

    suspend fun syncNearbyStops(
        center: GeoPoint,
        forceRefresh: Boolean = false,
    ): StopSyncResult

    suspend fun suggestStop(
        nameBn: String,
        nameEn: String,
        location: GeoPoint,
    ): StopActionResult

    suspend fun confirmStop(
        stopId: String,
        vote: Int = 1,
    ): StopActionResult

    suspend fun reportStop(
        stopId: String,
        reason: StopReportReason,
    ): StopActionResult

    suspend fun flushPendingActions(): StopSyncResult

    suspend fun refreshContributionCount()
}
