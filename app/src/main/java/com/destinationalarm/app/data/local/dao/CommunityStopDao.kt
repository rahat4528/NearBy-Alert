package com.destinationalarm.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.destinationalarm.app.data.local.entity.CommunityStopEntity
import com.destinationalarm.app.data.local.entity.PendingStopActionEntity
import com.destinationalarm.app.data.local.entity.SyncRegionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CommunityStopDao {
    @Query(
        """
        SELECT * FROM community_stops
        WHERE status != 'HIDDEN'
        ORDER BY confirmCount DESC, nameEn ASC
        """,
    )
    fun observeAllVisibleStops(): Flow<List<CommunityStopEntity>>

    @Query(
        """
        SELECT * FROM community_stops
        WHERE status != 'HIDDEN'
        ORDER BY confirmCount DESC, nameEn ASC
        """,
    )
    suspend fun getAllVisibleStops(): List<CommunityStopEntity>

    @Query(
        """
        SELECT * FROM community_stops
        WHERE status != 'HIDDEN'
          AND (
            lower(nameEn) LIKE '%' || lower(:query) || '%'
            OR nameBn LIKE '%' || :query || '%'
          )
        ORDER BY confirmCount DESC, nameEn ASC
        LIMIT 25
        """,
    )
    suspend fun searchVisibleStops(query: String): List<CommunityStopEntity>

    @Query("SELECT * FROM community_stops WHERE id = :id LIMIT 1")
    suspend fun getStopById(id: String): CommunityStopEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStops(stops: List<CommunityStopEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStop(stop: CommunityStopEntity)

    @Query("DELETE FROM community_stops WHERE id IN (:ids)")
    suspend fun deleteStopsByIds(ids: List<String>)

    @Query("DELETE FROM community_stops WHERE id = :id")
    suspend fun deleteStopById(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPendingAction(action: PendingStopActionEntity): Long

    @Update
    suspend fun updatePendingAction(action: PendingStopActionEntity)

    @Query("SELECT * FROM pending_stop_actions ORDER BY createdAtMs ASC")
    suspend fun getAllPendingActions(): List<PendingStopActionEntity>

    @Query("SELECT * FROM pending_stop_actions WHERE nextRetryAtMs <= :nowMs ORDER BY createdAtMs ASC")
    suspend fun getDuePendingActions(nowMs: Long): List<PendingStopActionEntity>

    @Query("DELETE FROM pending_stop_actions WHERE localId = :localId")
    suspend fun deletePendingAction(localId: Long)

    @Query("UPDATE pending_stop_actions SET stopId = :newStopId WHERE stopId = :oldStopId")
    suspend fun remapPendingStopId(
        oldStopId: String,
        newStopId: String,
    )

    @Query("SELECT * FROM sync_regions WHERE regionKey = :regionKey LIMIT 1")
    suspend fun getSyncRegion(regionKey: String): SyncRegionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSyncRegion(region: SyncRegionEntity)
}
