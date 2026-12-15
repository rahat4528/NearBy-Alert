package com.destinationalarm.app.domain.recorder

import com.destinationalarm.app.domain.model.Destination
import kotlinx.coroutines.flow.Flow

enum class TripEntryType {
    FIX,
    EVENT,
}

enum class TripEventType {
    NONE,
    ALARM_FIRED,
    EARLY_WARNING_FIRED,
    GEOFENCE_FIRED,
    SERVICE_RESTARTED_BY_WATCHDOG,
    GPS_LOST,
    GPS_RECOVERED,
}

data class RecordedTrip(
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
)

data class RecordedTripEntry(
    val id: Long = 0L,
    val tripId: Long,
    val timestampMs: Long,
    val entryType: TripEntryType,
    val eventType: TripEventType = TripEventType.NONE,
    val latitude: Double?,
    val longitude: Double?,
    val accuracyMeters: Float?,
    val speedMps: Float?,
    val distanceToDestMeters: Double?,
    val batteryPercent: Int,
    val serviceState: String,
    val triggerState: String,
    val note: String = "",
)

/**
 * Debug-only trip instrumentation contract.
 * Production release builds bind a zero-overhead no-op implementation.
 */
interface TripRecorder {
    suspend fun startTrip(destination: Destination): Long?

    suspend fun logFix(entry: RecordedTripEntry)

    suspend fun logEvent(
        eventType: TripEventType,
        latitude: Double? = null,
        longitude: Double? = null,
        accuracyMeters: Float? = null,
        speedMps: Float? = null,
        distanceToDestMeters: Double? = null,
        batteryPercent: Int = -1,
        serviceState: String = "",
        triggerState: String = "",
        note: String = "",
    )

    suspend fun endActiveTrip(timestampMs: Long = System.currentTimeMillis())

    fun currentActiveTripId(): Long?

    fun observeTrips(): Flow<List<RecordedTrip>>

    fun observeEntries(tripId: Long): Flow<List<RecordedTripEntry>>

    suspend fun getTripWithEntries(tripId: Long): Pair<RecordedTrip, List<RecordedTripEntry>>?

    suspend fun deleteTrip(tripId: Long)
}
