package com.destinationalarm.app.data.repository

import com.destinationalarm.app.data.local.dao.DestinationDao
import com.destinationalarm.app.data.local.entity.DestinationEntity
import com.destinationalarm.app.domain.model.Destination
import com.destinationalarm.app.domain.repository.DestinationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DestinationRepositoryImpl
    @Inject
    constructor(
        private val dao: DestinationDao,
    ) : DestinationRepository {
        override fun observeFavorites(): Flow<List<Destination>> =
            dao.observeFavorites().map { list -> list.map { it.toDomain() } }

        override fun observeRecents(limit: Int): Flow<List<Destination>> =
            dao.observeRecents(limit).map { list -> list.map { it.toDomain() } }

        override fun observeActiveAlarm(): Flow<Destination?> = dao.observeActiveAlarm().map { it?.toDomain() }

        override suspend fun getDestinationById(id: Long): Destination? = dao.getById(id)?.toDomain()

        override suspend fun saveDestination(destination: Destination): Long =
            dao.upsert(
                DestinationEntity.fromDomain(
                    destination.copy(lastUsedAt = System.currentTimeMillis()),
                ),
            )

        override suspend fun setActiveAlarm(destination: Destination): Long =
            dao.setAsActiveAlarm(DestinationEntity.fromDomain(destination))

        override suspend fun clearActiveAlarm() {
            dao.clearAllActiveAlarms()
        }

        override suspend fun toggleFavorite(
            id: Long,
            isFavorite: Boolean,
            label: String?,
        ) {
            dao.updateFavorite(id, isFavorite, label)
        }

        override suspend fun deleteDestination(id: Long) {
            dao.deleteById(id)
        }
    }
