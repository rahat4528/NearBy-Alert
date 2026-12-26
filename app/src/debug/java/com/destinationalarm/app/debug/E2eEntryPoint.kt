package com.destinationalarm.app.debug

import com.destinationalarm.app.data.alarm.AlarmStateHolder
import com.destinationalarm.app.data.tracking.TrackingSessionManager
import com.destinationalarm.app.domain.repository.DestinationRepository
import com.destinationalarm.app.domain.tracking.AlarmDispatcher
import com.destinationalarm.app.domain.trip.TripControlUseCase
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Lets instrumented tests reach the app's real singletons. It must live in the debug app, not in
 * androidTest: Hilt only wires entry points compiled together with the application component.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface E2eEntryPoint {
    fun destinationRepository(): DestinationRepository

    fun trackingSessionManager(): TrackingSessionManager

    fun alarmStateHolder(): AlarmStateHolder

    fun tripControlUseCase(): TripControlUseCase

    fun alarmDispatcher(): AlarmDispatcher
}
