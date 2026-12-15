package com.destinationalarm.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.destinationalarm.app.domain.model.Destination

@Entity(tableName = "destinations")
data class DestinationEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Int,
    val isFavorite: Boolean,
    val favoriteLabel: String?,
    val isActiveAlarm: Boolean,
    val lastUsedAt: Long,
    val createdAt: Long,
) {
    fun toDomain(): Destination =
        Destination(
            id = id,
            name = name,
            address = address,
            latitude = latitude,
            longitude = longitude,
            radiusMeters = radiusMeters,
            isFavorite = isFavorite,
            favoriteLabel = favoriteLabel,
            isActiveAlarm = isActiveAlarm,
            lastUsedAt = lastUsedAt,
            createdAt = createdAt,
        )

    companion object {
        fun fromDomain(domain: Destination): DestinationEntity =
            DestinationEntity(
                id = domain.id,
                name = domain.name,
                address = domain.address,
                latitude = domain.latitude,
                longitude = domain.longitude,
                radiusMeters = domain.radiusMeters,
                isFavorite = domain.isFavorite,
                favoriteLabel = domain.favoriteLabel,
                isActiveAlarm = domain.isActiveAlarm,
                lastUsedAt = domain.lastUsedAt,
                createdAt = domain.createdAt,
            )
    }
}
