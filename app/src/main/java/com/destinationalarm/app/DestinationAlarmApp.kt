package com.destinationalarm.app

import android.app.Application
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.domain.trip.QuickAccessSyncGateway
import com.destinationalarm.app.service.AlarmVoicePlayer
import com.destinationalarm.app.service.CommunityStopSyncScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import java.io.File
import javax.inject.Inject

@HiltAndroidApp
class DestinationAlarmApp : Application() {
    @Inject lateinit var settingsRepository: SettingsRepository

    @Inject lateinit var communityStopSyncScheduler: CommunityStopSyncScheduler

    @Inject lateinit var alarmVoicePlayer: AlarmVoicePlayer

    @Inject lateinit var quickAccessSyncGateway: QuickAccessSyncGateway

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        configureOsmdroid()
        alarmVoicePlayer.warmUpAndCheckAvailability()
        appScope.launch {
            val enabled = settingsRepository.settings.first().communityStopsEnabled
            communityStopSyncScheduler.schedulePeriodicSync(enabled)
            quickAccessSyncGateway.refreshQuickAccessSurfaces()
        }
    }

    private fun configureOsmdroid() {
        val osmConfig = Configuration.getInstance()
        osmConfig.userAgentValue = "$packageName/${BuildConfig.VERSION_NAME}"
        val cacheDir = File(cacheDir, "osmdroid").apply { mkdirs() }
        osmConfig.osmdroidBasePath = cacheDir
        osmConfig.osmdroidTileCache = File(cacheDir, "tiles").apply { mkdirs() }
    }
}
