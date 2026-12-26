package com.destinationalarm.app.di

import android.content.Context
import androidx.room.Room
import com.destinationalarm.app.debug.DebugTripDatabase
import com.destinationalarm.app.debug.DebugTripLogScreenProvider
import com.destinationalarm.app.debug.DebugVoiceFallbackPlayer
import com.destinationalarm.app.debug.RecordedTripDao
import com.destinationalarm.app.debug.RoomTripRecorder
import com.destinationalarm.app.domain.recorder.TripLogScreenProvider
import com.destinationalarm.app.domain.recorder.TripRecorder
import com.destinationalarm.app.domain.voice.VoiceFallbackPlayer
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DebugDatabaseModule {
    @Provides
    @Singleton
    fun provideDebugTripDatabase(
        @ApplicationContext context: Context,
    ): DebugTripDatabase =
        Room.databaseBuilder(
            context,
            DebugTripDatabase::class.java,
            "debug_trip_recorder.db",
        ).fallbackToDestructiveMigration().build()

    @Provides
    @Singleton
    fun provideRecordedTripDao(db: DebugTripDatabase): RecordedTripDao = db.recordedTripDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DebugRecorderBindingsModule {
    @Binds
    @Singleton
    abstract fun bindTripRecorder(impl: RoomTripRecorder): TripRecorder

    @Binds
    @Singleton
    abstract fun bindTripLogScreenProvider(impl: DebugTripLogScreenProvider): TripLogScreenProvider

    @Binds
    @Singleton
    abstract fun bindVoiceFallbackPlayer(impl: DebugVoiceFallbackPlayer): VoiceFallbackPlayer
}
