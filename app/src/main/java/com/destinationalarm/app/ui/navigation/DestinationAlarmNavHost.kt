package com.destinationalarm.app.ui.navigation

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.destinationalarm.app.domain.model.AppLanguage
import com.destinationalarm.app.domain.recorder.TripLogScreenProvider
import com.destinationalarm.app.service.TrackingForegroundService
import com.destinationalarm.app.ui.help.OemHelpScreen
import com.destinationalarm.app.ui.help.UserGuideScreen
import com.destinationalarm.app.ui.home.HomeScreen
import com.destinationalarm.app.ui.home.HomeViewModel
import com.destinationalarm.app.ui.onboarding.OnboardingScreen
import com.destinationalarm.app.ui.onboarding.OnboardingViewModel
import com.destinationalarm.app.ui.picker.DestinationPickerScreen
import com.destinationalarm.app.ui.picker.DestinationPickerViewModel
import com.destinationalarm.app.ui.settings.SettingsScreen
import com.destinationalarm.app.ui.settings.SettingsViewModel
import com.destinationalarm.app.ui.tracking.ActiveTrackingScreen
import com.destinationalarm.app.ui.tracking.ActiveTrackingViewModel

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val PICKER = "picker?destinationId={destinationId}"
    const val ACTIVE_TRACKING = "tracking"
    const val SETTINGS = "settings"
    const val OEM_HELP = "oem_help"
    const val USER_GUIDE = "user_guide"
    const val TRIP_LOG = "trip_log"

    fun pickerRoute(destinationId: Long? = null): String =
        if (destinationId != null && destinationId > 0L) {
            "picker?destinationId=$destinationId"
        } else {
            "picker?destinationId=-1"
        }
}

@Composable
fun DestinationAlarmNavHost(
    startDestination: String = Routes.HOME,
    externalRouteRequest: String? = null,
    onExternalRouteConsumed: () -> Unit = {},
    language: AppLanguage = AppLanguage.ENGLISH,
    tripLogScreenProvider: TripLogScreenProvider? = null,
) {
    val navController = rememberNavController()
    val context = LocalContext.current

    LaunchedEffect(externalRouteRequest) {
        val route = externalRouteRequest ?: return@LaunchedEffect
        navController.navigate(route) {
            launchSingleTop = true
        }
        onExternalRouteConsumed()
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
    ) {
        composable(Routes.ONBOARDING) {
            val viewModel: OnboardingViewModel = hiltViewModel()
            OnboardingScreen(
                viewModel = viewModel,
                canNavigateBack = navController.previousBackStackEntry != null,
                onNavigateBack = { navController.popBackStack() },
                onOpenOemHelp = { navController.navigate(Routes.OEM_HELP) },
                onCompleted = {
                    if (navController.previousBackStackEntry != null) {
                        navController.popBackStack()
                    } else {
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.ONBOARDING) { inclusive = true }
                        }
                    }
                },
            )
        }

        composable(Routes.HOME) {
            val viewModel: HomeViewModel = hiltViewModel()
            HomeScreen(
                viewModel = viewModel,
                onOpenPicker = { destinationId ->
                    navController.navigate(Routes.pickerRoute(destinationId))
                },
                onOpenActiveTracking = {
                    navController.navigate(Routes.ACTIVE_TRACKING)
                },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenOemHelp = { navController.navigate(Routes.OEM_HELP) },
                onOpenOnboarding = { navController.navigate(Routes.ONBOARDING) },
                onOpenUserGuide = { navController.navigate(Routes.USER_GUIDE) },
            )
        }

        composable(
            route = Routes.PICKER,
            arguments =
                listOf(
                    navArgument("destinationId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    },
                ),
        ) {
            val viewModel: DestinationPickerViewModel = hiltViewModel()
            DestinationPickerScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onAlarmConfirmed = { destinationId ->
                    val intent =
                        Intent(context, TrackingForegroundService::class.java).apply {
                            action = TrackingForegroundService.ACTION_START
                            putExtra(TrackingForegroundService.EXTRA_DESTINATION_ID, destinationId)
                        }
                    ContextCompat.startForegroundService(context, intent)
                    navController.navigate(Routes.ACTIVE_TRACKING) {
                        popUpTo(Routes.HOME)
                    }
                },
            )
        }

        composable(Routes.ACTIVE_TRACKING) {
            val viewModel: ActiveTrackingViewModel = hiltViewModel()
            ActiveTrackingScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack(Routes.HOME, inclusive = false)
                },
            )
        }

        composable(Routes.SETTINGS) {
            val viewModel: SettingsViewModel = hiltViewModel()
            SettingsScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onOpenOnboarding = { navController.navigate(Routes.ONBOARDING) },
                onOpenOemHelp = { navController.navigate(Routes.OEM_HELP) },
                onOpenUserGuide = { navController.navigate(Routes.USER_GUIDE) },
                onOpenTripLog =
                    if (tripLogScreenProvider?.isAvailable == true) {
                        { navController.navigate(Routes.TRIP_LOG) }
                    } else {
                        null
                    },
            )
        }

        composable(Routes.OEM_HELP) {
            OemHelpScreen(
                language = language,
                onNavigateBack = { navController.popBackStack() },
            )
        }

        if (tripLogScreenProvider?.isAvailable == true) {
            composable(Routes.TRIP_LOG) {
                tripLogScreenProvider.Content(
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable(Routes.USER_GUIDE) {
            UserGuideScreen(
                onNavigateBack = { navController.popBackStack() },
                onOpenOemHelp = { navController.navigate(Routes.OEM_HELP) },
                onOpenOnboarding = { navController.navigate(Routes.ONBOARDING) },
            )
        }
    }
}
