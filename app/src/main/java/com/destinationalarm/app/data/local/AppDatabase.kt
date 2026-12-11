package com.destinationalarm.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.destinationalarm.app.data.local.dao.DestinationDao
import com.destinationalarm.app.data.local.entity.DestinationEntity

@Database(
    entities = [DestinationEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun destinationDao(): DestinationDao
}
