package com.destinationalarm.app.domain.repository

import com.destinationalarm.app.domain.model.Destination
import kotlinx.coroutines.flow.Flow

interface DestinationRepository {
    fun observeFavorites(): Flow<List<Destination>>

    fun observeRecents(limit: Int = 15): Flow<List<Destination>>

    fun observeActiveAlarm(): Flow<Destination?>

    suspend fun getDestinationById(id: Long): Destination?

    suspend fun saveDestination(destination: Destination): Long

    suspend fun setActiveAlarm(destination: Destination): Long

    suspend fun clearActiveAlarm()

    suspend fun toggleFavorite(
        id: Long,
        isFavorite: Boolean,
        label: String? = null,
    )

    suspend fun deleteDestination(id: Long)
}
