package com.destinationalarm.app.di

import android.content.Context
import androidx.room.Room
import com.destinationalarm.app.data.local.AppDatabase
import com.destinationalarm.app.data.local.dao.CommunityStopDao
import com.destinationalarm.app.data.local.dao.DestinationDao
import com.destinationalarm.app.data.local.dao.GeocodingCacheDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideAppDatabase(
        @ApplicationContext context: Context,
    ): AppDatabase =
        Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "destination_alarm.db",
        ).fallbackToDestructiveMigration().build()

    @Provides
    @Singleton
    fun provideDestinationDao(database: AppDatabase): DestinationDao = database.destinationDao()

    @Provides
    @Singleton
    fun provideGeocodingCacheDao(database: AppDatabase): GeocodingCacheDao = database.geocodingCacheDao()

    @Provides
    @Singleton
    fun provideCommunityStopDao(database: AppDatabase): CommunityStopDao = database.communityStopDao()
}
