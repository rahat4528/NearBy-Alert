package com.destinationalarm.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.destinationalarm.app.data.local.entity.CachedGeocodeEntity

@Dao
interface GeocodingCacheDao {
    @Query("SELECT * FROM cached_geocodes WHERE cacheKey = :key LIMIT 1")
    suspend fun getByKey(key: String): CachedGeocodeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: CachedGeocodeEntity)

    @Query("DELETE FROM cached_geocodes WHERE cachedAtMs < :olderThanMs")
    suspend fun deleteOlderThan(olderThanMs: Long)
}
