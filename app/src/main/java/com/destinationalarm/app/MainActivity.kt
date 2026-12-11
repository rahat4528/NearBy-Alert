package com.destinationalarm.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.destinationalarm.app.domain.model.ThemeMode
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.ui.navigation.DestinationAlarmNavHost
import com.destinationalarm.app.ui.theme.DestinationAlarmTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by settingsRepository.settings.collectAsStateWithLifecycle(
                initialValue = com.destinationalarm.app.domain.model.AppSettings()
            )
            DestinationAlarmTheme(
                themeMode = settings.themeMode
            ) {
                DestinationAlarmNavHost()
            }
        }
    }
}
