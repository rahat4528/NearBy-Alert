package com.destinationalarm.app.service

import android.app.AlertDialog
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.service.quicksettings.PendingIntentActivityWrapper
import androidx.core.service.quicksettings.TileServiceCompat
import com.destinationalarm.app.MainActivity
import com.destinationalarm.app.R
import com.destinationalarm.app.data.trip.LauncherShortcutManager
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.domain.trip.StartTripResult
import com.destinationalarm.app.domain.trip.TripControlUseCase
import com.destinationalarm.app.domain.util.DistanceCalculator
import com.destinationalarm.app.quickaccess.NearByGlanceWidget
import com.destinationalarm.app.ui.i18n.localizedFor
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@EntryPoint
@InstallIn(SingletonComponent::class)
interface QuickTileEntryPoint {
    fun tripControlUseCase(): TripControlUseCase

    fun settingsRepository(): SettingsRepository
}

class TripQuickSettingsTileService : TileService() {
    private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        refreshTileState()
    }

    override fun onClick() {
        super.onClick()
        tileScope.launch {
            val useCase = entryPoint().tripControlUseCase()
            val snapshot = useCase.getTripState()

            if (snapshot.permissionsMissing || snapshot.gpsDisabled) {
                val route =
                    if (snapshot.permissionsMissing) {
                        NearByGlanceWidget.ROUTE_ONBOARDING
                    } else {
                        NearByGlanceWidget.ROUTE_PICKER
                    }
                openAppAndCollapse(
                    Intent(this@TripQuickSettingsTileService, MainActivity::class.java).apply {
                        putExtra(NearByGlanceWidget.EXTRA_OPEN_ROUTE, route)
                    },
                )
                return@launch
            }

            if (snapshot.isTracking) {
                val destName = snapshot.activeDestination?.name.orEmpty()
                if (isLocked) {
                    unlockAndRun {
                        showCancelConfirmationDialog(destName)
                    }
                } else {
                    showCancelConfirmationDialog(destName)
                }
                return@launch
            }

            val launchStart = {
                tileScope.launch {
                    when (val result = useCase.startTrip(destinationId = null, useLastUsedRadius = true)) {
                        is StartTripResult.Started -> refreshTileState()
                        is StartTripResult.RequiresForegroundUiRoute -> {
                            openAppAndCollapse(
                                Intent(this@TripQuickSettingsTileService, MainActivity::class.java).apply {
                                    action = LauncherShortcutManager.ACTION_SHORTCUT_START_TRIP
                                    putExtra(LauncherShortcutManager.EXTRA_DESTINATION_ID, result.destinationId)
                                },
                            )
                        }
                        StartTripResult.DestinationNotFound -> {
                            openAppAndCollapse(
                                Intent(this@TripQuickSettingsTileService, MainActivity::class.java).apply {
                                    putExtra(NearByGlanceWidget.EXTRA_OPEN_ROUTE, NearByGlanceWidget.ROUTE_PICKER)
                                },
                            )
                        }
                        StartTripResult.PermissionsMissing,
                        StartTripResult.GpsDisabled,
                        -> {
                            openAppAndCollapse(
                                Intent(this@TripQuickSettingsTileService, MainActivity::class.java).apply {
                                    putExtra(NearByGlanceWidget.EXTRA_OPEN_ROUTE, NearByGlanceWidget.ROUTE_ONBOARDING)
                                },
                            )
                        }
                    }
                }
            }

            if (isLocked) {
                unlockAndRun { launchStart() }
            } else {
                launchStart()
            }
        }
    }

    override fun onDestroy() {
        tileScope.cancel()
        super.onDestroy()
    }

    private fun refreshTileState() {
        tileScope.launch {
            val tile = qsTile ?: return@launch
            val ep = entryPoint()
            val snapshot = ep.tripControlUseCase().getTripState()
            val lang = ep.settingsRepository().settings.first().language
            val localized = localizedFor(lang)

            when {
                snapshot.permissionsMissing || snapshot.gpsDisabled -> {
                    tile.state = Tile.STATE_UNAVAILABLE
                    tile.label = localized.getString(R.string.tile_label)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        tile.subtitle = localized.getString(R.string.tile_unavailable)
                    }
                }
                snapshot.isTracking -> {
                    tile.state = Tile.STATE_ACTIVE
                    tile.label =
                        snapshot.activeDestination?.name?.take(18)
                            ?: localized.getString(R.string.tile_label)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        tile.subtitle =
                            snapshot.remainingDistanceMeters?.let { meters ->
                                DistanceCalculator.formatDistance(meters, snapshot.distanceUnit)
                            } ?: localized.getString(R.string.tracking_waiting_gps)
                    }
                }
                else -> {
                    tile.state = Tile.STATE_INACTIVE
                    tile.label = localized.getString(R.string.tile_label)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val firstFav = snapshot.topFavorites.firstOrNull()
                        tile.subtitle =
                            if (firstFav != null) {
                                val favTitle =
                                    (firstFav.favoriteLabel?.takeIf { it.isNotBlank() } ?: firstFav.name).take(14)
                                localized.getString(R.string.tile_start_favorite, favTitle)
                            } else {
                                localized.getString(R.string.tile_set_destination)
                            }
                    }
                }
            }
            tile.updateTile()
        }
    }

    private fun showCancelConfirmationDialog(destName: String) {
        tileScope.launch {
            val lang = entryPoint().settingsRepository().settings.first().language
            val localized = localizedFor(lang)
            val dialog =
                AlertDialog.Builder(this@TripQuickSettingsTileService)
                    .setTitle(localized.getString(R.string.tile_cancel_dialog_title))
                    .setMessage(localized.getString(R.string.tile_cancel_dialog_body, destName))
                    .setPositiveButton(localized.getString(R.string.tile_cancel_confirm)) { _, _ ->
                        tileScope.launch {
                            entryPoint().tripControlUseCase().cancelTrip()
                            refreshTileState()
                        }
                    }
                    .setNegativeButton(localized.getString(R.string.tile_keep_tracking), null)
                    .create()
            runCatching { showDialog(dialog) }
        }
    }

    private fun openAppAndCollapse(intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val wrapper =
            PendingIntentActivityWrapper(
                this,
                8201,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT,
                false,
            )
        TileServiceCompat.startActivityAndCollapse(this, wrapper)
    }

    private fun entryPoint(): QuickTileEntryPoint =
        EntryPointAccessors.fromApplication(applicationContext, QuickTileEntryPoint::class.java)
}
