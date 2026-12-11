package com.destinationalarm.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.destinationalarm.app.domain.model.AppSettings
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.ui.i18n.AppStringsProvider
import com.destinationalarm.app.ui.i18n.LocalAppStrings
import com.destinationalarm.app.ui.navigation.DestinationAlarmNavHost
import com.destinationalarm.app.ui.navigation.Routes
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
            val loadedSettings by settingsRepository.settings.collectAsStateWithLifecycle(
                initialValue = null
            )
            val settings = loadedSettings ?: AppSettings()
            val strings = AppStringsProvider.forLanguage(settings.language)

            CompositionLocalProvider(LocalAppStrings provides strings) {
                DestinationAlarmTheme(themeMode = settings.themeMode) {
                    loadedSettings?.let { resolved ->
                        val startRoute = if (resolved.onboardingCompleted) {
                            Routes.HOME
                        } else {
                            Routes.ONBOARDING
                        }
                        DestinationAlarmNavHost(
                            startDestination = startRoute,
                            language = resolved.language
                        )
                    }
                }
            }
        }
    }
}
