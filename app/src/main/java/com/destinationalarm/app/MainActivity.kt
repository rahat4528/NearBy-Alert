package com.destinationalarm.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.destinationalarm.app.data.trip.LauncherShortcutManager
import com.destinationalarm.app.domain.model.AppSettings
import com.destinationalarm.app.domain.recorder.TripLogScreenProvider
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.domain.trip.StartTripResult
import com.destinationalarm.app.domain.trip.TripControlUseCase
import com.destinationalarm.app.quickaccess.NearByGlanceWidget
import com.destinationalarm.app.ui.i18n.localizedFor
import com.destinationalarm.app.ui.navigation.DestinationAlarmNavHost
import com.destinationalarm.app.ui.navigation.Routes
import com.destinationalarm.app.ui.theme.DestinationAlarmTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var tripLogScreenProvider: TripLogScreenProvider

    @Inject
    lateinit var tripControlUseCase: TripControlUseCase

    private var requestedExternalRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)
        setContent {
            val loadedSettings by settingsRepository.settings.collectAsStateWithLifecycle(
                initialValue = null,
            )
            val settings = loadedSettings ?: AppSettings()
            val baseContext = LocalContext.current
            val localizedContext =
                remember(settings.language, baseContext) {
                    baseContext.localizedFor(settings.language)
                }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedContext.resources.configuration,
            ) {
                DestinationAlarmTheme(themeMode = settings.themeMode) {
                    loadedSettings?.let { resolved ->
                        val startRoute =
                            requestedExternalRoute ?: if (resolved.onboardingCompleted) {
                                Routes.HOME
                            } else {
                                Routes.ONBOARDING
                            }
                        DestinationAlarmNavHost(
                            startDestination = startRoute,
                            externalRouteRequest = requestedExternalRoute,
                            onExternalRouteConsumed = { requestedExternalRoute = null },
                            language = resolved.language,
                            tripLogScreenProvider = tripLogScreenProvider,
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(incoming: Intent?) {
        if (incoming == null) return
        if (incoming.action == LauncherShortcutManager.ACTION_SHORTCUT_START_TRIP) {
            val destId = incoming.getLongExtra(LauncherShortcutManager.EXTRA_DESTINATION_ID, -1L)
            lifecycleScope.launch {
                val res =
                    tripControlUseCase.startTrip(
                        destinationId = destId.takeIf { it > 0L },
                        useLastUsedRadius = true,
                    )
                requestedExternalRoute =
                    when (res) {
                        is StartTripResult.Started,
                        is StartTripResult.RequiresForegroundUiRoute,
                        -> Routes.ACTIVE_TRACKING
                        StartTripResult.PermissionsMissing -> Routes.ONBOARDING
                        StartTripResult.GpsDisabled,
                        StartTripResult.DestinationNotFound,
                        -> Routes.pickerRoute()
                    }
            }
            return
        }

        when (incoming.getStringExtra(NearByGlanceWidget.EXTRA_OPEN_ROUTE)) {
            NearByGlanceWidget.ROUTE_ONBOARDING -> requestedExternalRoute = Routes.ONBOARDING
            NearByGlanceWidget.ROUTE_ACTIVE_TRACKING -> requestedExternalRoute = Routes.ACTIVE_TRACKING
            NearByGlanceWidget.ROUTE_PICKER -> requestedExternalRoute = Routes.pickerRoute()
        }
    }
}
