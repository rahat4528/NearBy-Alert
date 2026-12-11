package com.destinationalarm.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import org.osmdroid.config.Configuration
import java.io.File

@HiltAndroidApp
class DestinationAlarmApp : Application() {
    override fun onCreate() {
        super.onCreate()
        configureOsmdroid()
    }

    private fun configureOsmdroid() {
        val osmConfig = Configuration.getInstance()
        osmConfig.userAgentValue = "$packageName/${BuildConfig.VERSION_NAME}"
        val cacheDir = File(cacheDir, "osmdroid").apply { mkdirs() }
        osmConfig.osmdroidBasePath = cacheDir
        osmConfig.osmdroidTileCache = File(cacheDir, "tiles").apply { mkdirs() }
    }
}
