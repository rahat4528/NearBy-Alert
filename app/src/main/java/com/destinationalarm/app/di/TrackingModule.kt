package com.destinationalarm.app.di

import com.destinationalarm.app.domain.tracking.AlarmDispatcher
import com.destinationalarm.app.service.NotificationAlarmDispatcher
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class TrackingModule {

    @Binds
    @Singleton
    abstract fun bindAlarmDispatcher(
        impl: NotificationAlarmDispatcher
    ): AlarmDispatcher
}
