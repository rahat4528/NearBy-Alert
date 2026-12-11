package com.destinationalarm.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.destinationalarm.app.data.local.dao.DestinationDao
import com.destinationalarm.app.data.local.dao.GeocodingCacheDao
import com.destinationalarm.app.data.local.entity.CachedGeocodeEntity
import com.destinationalarm.app.data.local.entity.DestinationEntity

@Database(
    entities = [DestinationEntity::class, CachedGeocodeEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun destinationDao(): DestinationDao
    abstract fun geocodingCacheDao(): GeocodingCacheDao
}
