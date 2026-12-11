package com.destinationalarm.app.di

import com.destinationalarm.app.debug.NoOpTripLogScreenProvider
import com.destinationalarm.app.debug.NoOpTripRecorder
import com.destinationalarm.app.domain.recorder.TripLogScreenProvider
import com.destinationalarm.app.domain.recorder.TripRecorder
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ReleaseRecorderModule {

    @Binds
    @Singleton
    abstract fun bindTripRecorder(impl: NoOpTripRecorder): TripRecorder

    @Binds
    @Singleton
    abstract fun bindTripLogScreenProvider(impl: NoOpTripLogScreenProvider): TripLogScreenProvider
}
