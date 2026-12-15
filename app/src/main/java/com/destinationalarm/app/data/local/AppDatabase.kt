package com.destinationalarm.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.destinationalarm.app.data.local.dao.CommunityStopDao
import com.destinationalarm.app.data.local.dao.DestinationDao
import com.destinationalarm.app.data.local.dao.GeocodingCacheDao
import com.destinationalarm.app.data.local.entity.CachedGeocodeEntity
import com.destinationalarm.app.data.local.entity.CommunityStopEntity
import com.destinationalarm.app.data.local.entity.DestinationEntity
import com.destinationalarm.app.data.local.entity.PendingStopActionEntity
import com.destinationalarm.app.data.local.entity.SyncRegionEntity

@Database(
    entities = [
        DestinationEntity::class,
        CachedGeocodeEntity::class,
        CommunityStopEntity::class,
        PendingStopActionEntity::class,
        SyncRegionEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun destinationDao(): DestinationDao

    abstract fun geocodingCacheDao(): GeocodingCacheDao

    abstract fun communityStopDao(): CommunityStopDao
}
