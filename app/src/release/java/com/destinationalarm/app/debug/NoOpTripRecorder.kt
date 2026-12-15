package com.destinationalarm.app.debug

import androidx.compose.runtime.Composable
import com.destinationalarm.app.domain.model.Destination
import com.destinationalarm.app.domain.recorder.RecordedTrip
import com.destinationalarm.app.domain.recorder.RecordedTripEntry
import com.destinationalarm.app.domain.recorder.TripEventType
import com.destinationalarm.app.domain.recorder.TripLogScreenProvider
import com.destinationalarm.app.domain.recorder.TripRecorder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NoOpTripRecorder
    @Inject
    constructor() : TripRecorder {
        override suspend fun startTrip(destination: Destination): Long? = null

        override suspend fun logFix(entry: RecordedTripEntry) = Unit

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
        ) = Unit

        override suspend fun endActiveTrip(timestampMs: Long) = Unit

        override fun currentActiveTripId(): Long? = null

        override fun observeTrips(): Flow<List<RecordedTrip>> = emptyFlow()

        override fun observeEntries(tripId: Long): Flow<List<RecordedTripEntry>> = emptyFlow()

        override suspend fun getTripWithEntries(tripId: Long): Pair<RecordedTrip, List<RecordedTripEntry>>? = null

        override suspend fun deleteTrip(tripId: Long) = Unit
    }

@Singleton
class NoOpTripLogScreenProvider
    @Inject
    constructor() : TripLogScreenProvider {
        override val isAvailable: Boolean = false

        @Composable
        override fun Content(onNavigateBack: () -> Unit) = Unit
    }
