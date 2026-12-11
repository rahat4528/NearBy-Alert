package com.destinationalarm.app.di

import com.destinationalarm.app.data.location.FusedLocationProvider
import com.destinationalarm.app.data.repository.CompositePlaceSearchRepository
import com.destinationalarm.app.data.repository.DestinationRepositoryImpl
import com.destinationalarm.app.data.repository.SettingsRepositoryImpl
import com.destinationalarm.app.domain.repository.DestinationRepository
import com.destinationalarm.app.domain.repository.LocationProvider
import com.destinationalarm.app.domain.repository.PlaceSearchRepository
import com.destinationalarm.app.domain.repository.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindDestinationRepository(
        impl: DestinationRepositoryImpl
    ): DestinationRepository

    @Binds
    @Singleton
    abstract fun bindPlaceSearchRepository(
        impl: CompositePlaceSearchRepository
    ): PlaceSearchRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(
        impl: SettingsRepositoryImpl
    ): SettingsRepository

    @Binds
    @Singleton
    abstract fun bindLocationProvider(
        impl: FusedLocationProvider
    ): LocationProvider
}
