package com.destinationalarm.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_geocodes")
data class CachedGeocodeEntity(
    @PrimaryKey
    val cacheKey: String,
    val payloadJson: String,
    val cachedAtMs: Long,
)
