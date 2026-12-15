package com.destinationalarm.app.debug

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import com.destinationalarm.app.domain.recorder.RecordedTrip
import com.destinationalarm.app.domain.recorder.RecordedTripEntry
import com.destinationalarm.app.domain.recorder.TripEntryType
import com.destinationalarm.app.domain.recorder.TripEventType
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "recorded_trips")
data class RecordedTripEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val destinationName: String,
    val destinationLat: Double,
    val destinationLng: Double,
    val radiusMeters: Int,
    val startedAtMs: Long,
    val endedAtMs: Long? = null,
    val alarmFiredAtMs: Long? = null,
    val fixCount: Int = 0,
    val eventCount: Int = 0,
) {
    fun toDomain(): RecordedTrip =
        RecordedTrip(
            id = id,
            destinationName = destinationName,
            destinationLat = destinationLat,
            destinationLng = destinationLng,
            radiusMeters = radiusMeters,
            startedAtMs = startedAtMs,
            endedAtMs = endedAtMs,
            alarmFiredAtMs = alarmFiredAtMs,
            fixCount = fixCount,
            eventCount = eventCount,
        )
}

@Entity(
    tableName = "recorded_trip_entries",
    foreignKeys = [
        ForeignKey(
            entity = RecordedTripEntity::class,
            parentColumns = ["id"],
            childColumns = ["tripId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("tripId"), Index("timestampMs")],
)
data class RecordedTripEntryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val tripId: Long,
    val timestampMs: Long,
    val entryType: String,
    val eventType: String,
    val latitude: Double?,
    val longitude: Double?,
    val accuracyMeters: Float?,
    val speedMps: Float?,
    val distanceToDestMeters: Double?,
    val batteryPercent: Int,
    val serviceState: String,
    val triggerState: String,
    val note: String,
) {
    fun toDomain(): RecordedTripEntry =
        RecordedTripEntry(
            id = id,
            tripId = tripId,
            timestampMs = timestampMs,
            entryType = runCatching { TripEntryType.valueOf(entryType) }.getOrDefault(TripEntryType.FIX),
            eventType = runCatching { TripEventType.valueOf(eventType) }.getOrDefault(TripEventType.NONE),
            latitude = latitude,
            longitude = longitude,
            accuracyMeters = accuracyMeters,
            speedMps = speedMps,
            distanceToDestMeters = distanceToDestMeters,
            batteryPercent = batteryPercent,
            serviceState = serviceState,
            triggerState = triggerState,
            note = note,
        )

    companion object {
        fun fromDomain(entry: RecordedTripEntry): RecordedTripEntryEntity =
            RecordedTripEntryEntity(
                id = entry.id,
                tripId = entry.tripId,
                timestampMs = entry.timestampMs,
                entryType = entry.entryType.name,
                eventType = entry.eventType.name,
                latitude = entry.latitude,
                longitude = entry.longitude,
                accuracyMeters = entry.accuracyMeters,
                speedMps = entry.speedMps,
                distanceToDestMeters = entry.distanceToDestMeters,
                batteryPercent = entry.batteryPercent,
                serviceState = entry.serviceState,
                triggerState = entry.triggerState,
                note = entry.note,
            )
    }
}

@Dao
interface RecordedTripDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrip(trip: RecordedTripEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntry(entry: RecordedTripEntryEntity): Long

    @Query("SELECT * FROM recorded_trips ORDER BY startedAtMs DESC")
    fun observeTrips(): Flow<List<RecordedTripEntity>>

    @Query("SELECT * FROM recorded_trip_entries WHERE tripId = :tripId ORDER BY timestampMs ASC")
    fun observeEntries(tripId: Long): Flow<List<RecordedTripEntryEntity>>

    @Query("SELECT * FROM recorded_trips WHERE id = :tripId LIMIT 1")
    suspend fun getTrip(tripId: Long): RecordedTripEntity?

    @Query("SELECT * FROM recorded_trip_entries WHERE tripId = :tripId ORDER BY timestampMs ASC")
    suspend fun getEntries(tripId: Long): List<RecordedTripEntryEntity>

    @Query("UPDATE recorded_trips SET fixCount = fixCount + 1 WHERE id = :tripId")
    suspend fun incrementFixCount(tripId: Long)

    @Query("UPDATE recorded_trips SET eventCount = eventCount + 1 WHERE id = :tripId")
    suspend fun incrementEventCount(tripId: Long)

    @Query("UPDATE recorded_trips SET alarmFiredAtMs = :timestampMs WHERE id = :tripId AND alarmFiredAtMs IS NULL")
    suspend fun markAlarmFired(
        tripId: Long,
        timestampMs: Long,
    )

    @Query("UPDATE recorded_trips SET endedAtMs = :endedAtMs WHERE id = :tripId")
    suspend fun markEnded(
        tripId: Long,
        endedAtMs: Long,
    )

    @Query("DELETE FROM recorded_trips WHERE id = :tripId")
    suspend fun deleteTrip(tripId: Long)
}

@Database(
    entities = [RecordedTripEntity::class, RecordedTripEntryEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class DebugTripDatabase : RoomDatabase() {
    abstract fun recordedTripDao(): RecordedTripDao
}
