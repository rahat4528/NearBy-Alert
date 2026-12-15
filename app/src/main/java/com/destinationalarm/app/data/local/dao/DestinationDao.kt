package com.destinationalarm.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.destinationalarm.app.data.local.entity.DestinationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DestinationDao {
    @Query("SELECT * FROM destinations WHERE isFavorite = 1 ORDER BY lastUsedAt DESC")
    fun observeFavorites(): Flow<List<DestinationEntity>>

    @Query("SELECT * FROM destinations ORDER BY lastUsedAt DESC LIMIT :limit")
    fun observeRecents(limit: Int): Flow<List<DestinationEntity>>

    @Query("SELECT * FROM destinations WHERE isActiveAlarm = 1 LIMIT 1")
    fun observeActiveAlarm(): Flow<DestinationEntity?>

    @Query("SELECT * FROM destinations WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DestinationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DestinationEntity): Long

    @Query("UPDATE destinations SET isActiveAlarm = 0 WHERE isActiveAlarm = 1")
    suspend fun clearAllActiveAlarms()

    @Transaction
    suspend fun setAsActiveAlarm(entity: DestinationEntity): Long {
        clearAllActiveAlarms()
        return upsert(entity.copy(isActiveAlarm = true, lastUsedAt = System.currentTimeMillis()))
    }

    @Query("UPDATE destinations SET isFavorite = :isFavorite, favoriteLabel = :label WHERE id = :id")
    suspend fun updateFavorite(
        id: Long,
        isFavorite: Boolean,
        label: String?,
    )

    @Query("DELETE FROM destinations WHERE id = :id")
    suspend fun deleteById(id: Long)
}
