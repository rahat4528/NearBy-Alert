package com.destinationalarm.app.di

import com.destinationalarm.app.data.location.FusedLocationProvider
import com.destinationalarm.app.data.remote.supabase.OkHttpSupabaseStopService
import com.destinationalarm.app.data.remote.supabase.SupabaseStopService
import com.destinationalarm.app.data.repository.CompositeGeocodingProvider
import com.destinationalarm.app.data.repository.DestinationRepositoryImpl
import com.destinationalarm.app.data.repository.SettingsRepositoryImpl
import com.destinationalarm.app.data.repository.StopRepositoryImpl
import com.destinationalarm.app.data.trip.AndroidQuickAccessSyncGateway
import com.destinationalarm.app.data.trip.AndroidTripRuntimeGateway
import com.destinationalarm.app.data.wear.PlayServicesWearBridge
import com.destinationalarm.app.data.wear.PlayServicesWearDataLayerGateway
import com.destinationalarm.app.domain.repository.DestinationRepository
import com.destinationalarm.app.domain.repository.GeocodingProvider
import com.destinationalarm.app.domain.repository.LocationProvider
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.domain.repository.StopRepository
import com.destinationalarm.app.domain.trip.QuickAccessSyncGateway
import com.destinationalarm.app.domain.trip.TripRuntimeGateway
import com.destinationalarm.app.domain.wear.WearBridge
import com.destinationalarm.app.domain.wear.WearDataLayerGateway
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
    abstract fun bindDestinationRepository(impl: DestinationRepositoryImpl): DestinationRepository

    @Binds
    @Singleton
    abstract fun bindGeocodingProvider(impl: CompositeGeocodingProvider): GeocodingProvider

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository

    @Binds
    @Singleton
    abstract fun bindLocationProvider(impl: FusedLocationProvider): LocationProvider

    @Binds
    @Singleton
    abstract fun bindSupabaseStopService(impl: OkHttpSupabaseStopService): SupabaseStopService

    @Binds
    @Singleton
    abstract fun bindStopRepository(impl: StopRepositoryImpl): StopRepository

    @Binds
    @Singleton
    abstract fun bindWearDataLayerGateway(impl: PlayServicesWearDataLayerGateway): WearDataLayerGateway

    @Binds
    @Singleton
    abstract fun bindWearBridge(impl: PlayServicesWearBridge): WearBridge

    @Binds
    @Singleton
    abstract fun bindTripRuntimeGateway(impl: AndroidTripRuntimeGateway): TripRuntimeGateway

    @Binds
    @Singleton
    abstract fun bindQuickAccessSyncGateway(impl: AndroidQuickAccessSyncGateway): QuickAccessSyncGateway
}
