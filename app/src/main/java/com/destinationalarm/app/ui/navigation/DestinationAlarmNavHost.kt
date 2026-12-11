package com.destinationalarm.app.ui.navigation

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.destinationalarm.app.service.TrackingForegroundService
import com.destinationalarm.app.ui.home.HomeScreen
import com.destinationalarm.app.ui.home.HomeViewModel
import com.destinationalarm.app.ui.picker.DestinationPickerScreen
import com.destinationalarm.app.ui.picker.DestinationPickerViewModel
import com.destinationalarm.app.ui.tracking.ActiveTrackingScreen
import com.destinationalarm.app.ui.tracking.ActiveTrackingViewModel

object Routes {
    const val HOME = "home"
    const val PICKER = "picker?destinationId={destinationId}"
    const val ACTIVE_TRACKING = "tracking"

    fun pickerRoute(destinationId: Long? = null): String =
        if (destinationId != null && destinationId > 0L) {
            "picker?destinationId=$destinationId"
        } else {
            "picker?destinationId=-1"
        }
}

@Composable
fun DestinationAlarmNavHost() {
    val navController = rememberNavController()
    val context = LocalContext.current

    NavHost(
        navController = navController,
        startDestination = Routes.HOME
    ) {
        composable(Routes.HOME) {
            val viewModel: HomeViewModel = hiltViewModel()
            HomeScreen(
                viewModel = viewModel,
                onOpenPicker = { destinationId ->
                    navController.navigate(Routes.pickerRoute(destinationId))
                },
                onOpenActiveTracking = {
                    navController.navigate(Routes.ACTIVE_TRACKING)
                }
            )
        }

        composable(
            route = Routes.PICKER,
            arguments = listOf(
                navArgument("destinationId") {
                    type = NavType.LongType
                    defaultValue = -1L
                }
            )
        ) {
            val viewModel: DestinationPickerViewModel = hiltViewModel()
            DestinationPickerScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onAlarmConfirmed = { destinationId ->
                    val intent = Intent(context, TrackingForegroundService::class.java).apply {
                        action = TrackingForegroundService.ACTION_START
                        putExtra(TrackingForegroundService.EXTRA_DESTINATION_ID, destinationId)
                    }
                    ContextCompat.startForegroundService(context, intent)
                    navController.navigate(Routes.ACTIVE_TRACKING) {
                        popUpTo(Routes.HOME)
                    }
                }
            )
        }

        composable(Routes.ACTIVE_TRACKING) {
            val viewModel: ActiveTrackingViewModel = hiltViewModel()
            ActiveTrackingScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack(Routes.HOME, inclusive = false)
                }
            )
        }
    }
}
