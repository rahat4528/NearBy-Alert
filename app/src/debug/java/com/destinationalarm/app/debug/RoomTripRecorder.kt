package com.destinationalarm.app.debug

import com.destinationalarm.app.domain.model.Destination
import com.destinationalarm.app.domain.recorder.RecordedTrip
import com.destinationalarm.app.domain.recorder.RecordedTripEntry
import com.destinationalarm.app.domain.recorder.TripEntryType
import com.destinationalarm.app.domain.recorder.TripEventType
import com.destinationalarm.app.domain.recorder.TripRecorder
import com.destinationalarm.app.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomTripRecorder
    @Inject
    constructor(
        private val dao: RecordedTripDao,
        private val settingsRepository: SettingsRepository,
    ) : TripRecorder {
        @Volatile
        private var activeTripId: Long? = null

        private suspend fun isRecordingEnabled(): Boolean = settingsRepository.settings.first().tripRecorderEnabled

        override suspend fun startTrip(destination: Destination): Long? {
            if (!isRecordingEnabled()) {
                activeTripId = null
                return null
            }
            val id =
                dao.insertTrip(
                    RecordedTripEntity(
                        destinationName = destination.name,
                        destinationLat = destination.latitude,
                        destinationLng = destination.longitude,
                        radiusMeters = destination.radiusMeters,
                        startedAtMs = System.currentTimeMillis(),
                    ),
                )
            activeTripId = id
            return id
        }

        override suspend fun logFix(entry: RecordedTripEntry) {
            val tripId = activeTripId ?: return
            if (!isRecordingEnabled()) return
            dao.insertEntry(
                RecordedTripEntryEntity.fromDomain(
                    entry.copy(tripId = tripId, entryType = TripEntryType.FIX),
                ),
            )
            dao.incrementFixCount(tripId)
        }

        override suspend fun logEvent(
            eventType: TripEventType,
            latitude: Double?,
            longitude: Double?,
            accuracyMeters: Float?,
            speedMps: Float?,
            distanceToDestMeters: Double?,
            batteryPercent: Int,
            serviceState: String,
            triggerState: String,
            note: String,
        ) {
            val tripId = activeTripId ?: return
            if (!isRecordingEnabled()) return
            val now = System.currentTimeMillis()
            dao.insertEntry(
                RecordedTripEntryEntity.fromDomain(
                    RecordedTripEntry(
                        tripId = tripId,
                        timestampMs = now,
                        entryType = TripEntryType.EVENT,
                        eventType = eventType,
                        latitude = latitude,
                        longitude = longitude,
                        accuracyMeters = accuracyMeters,
                        speedMps = speedMps,
                        distanceToDestMeters = distanceToDestMeters,
                        batteryPercent = batteryPercent,
                        serviceState = serviceState,
                        triggerState = triggerState,
                        note = note,
                    ),
                ),
            )
            dao.incrementEventCount(tripId)
            if (eventType == TripEventType.ALARM_FIRED || eventType == TripEventType.GEOFENCE_FIRED) {
                dao.markAlarmFired(tripId, now)
            }
        }

        override suspend fun endActiveTrip(timestampMs: Long) {
            val tripId = activeTripId ?: return
            activeTripId = null
            dao.markEnded(tripId, timestampMs)
        }

        override fun currentActiveTripId(): Long? = activeTripId

        override fun observeTrips(): Flow<List<RecordedTrip>> =
            dao.observeTrips().map { list -> list.map { it.toDomain() } }

        override fun observeEntries(tripId: Long): Flow<List<RecordedTripEntry>> =
            dao.observeEntries(tripId).map { list -> list.map { it.toDomain() } }

        override suspend fun getTripWithEntries(tripId: Long): Pair<RecordedTrip, List<RecordedTripEntry>>? {
            val trip = dao.getTrip(tripId)?.toDomain() ?: return null
            val entries = dao.getEntries(tripId).map { it.toDomain() }
            return trip to entries
        }

        override suspend fun deleteTrip(tripId: Long) {
            if (activeTripId == tripId) {
                activeTripId = null
            }
            dao.deleteTrip(tripId)
        }
    }
