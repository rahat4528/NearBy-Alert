package com.destinationalarm.app.data.trip

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.glance.appwidget.updateAll
import com.destinationalarm.app.MainActivity
import com.destinationalarm.app.R
import com.destinationalarm.app.data.health.SystemHealthMonitor
import com.destinationalarm.app.data.tracking.TrackingSessionManager
import com.destinationalarm.app.domain.model.Destination
import com.destinationalarm.app.domain.repository.DestinationRepository
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.domain.tracking.TrackingState
import com.destinationalarm.app.domain.trip.QuickAccessSyncGateway
import com.destinationalarm.app.domain.trip.ServiceStartOutcome
import com.destinationalarm.app.domain.trip.TripReadinessStatus
import com.destinationalarm.app.domain.trip.TripRuntimeGateway
import com.destinationalarm.app.quickaccess.NearByGlanceWidget
import com.destinationalarm.app.service.GeofenceManager
import com.destinationalarm.app.service.TrackingForegroundService
import com.destinationalarm.app.service.TrackingWatchdogScheduler
import com.destinationalarm.app.service.TripQuickSettingsTileService
import com.destinationalarm.app.ui.i18n.localizedFor
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidTripRuntimeGateway
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val sessionManager: TrackingSessionManager,
        private val systemHealthMonitor: SystemHealthMonitor,
        private val geofenceManager: GeofenceManager,
        private val watchdogScheduler: TrackingWatchdogScheduler,
    ) : TripRuntimeGateway {
        override fun currentTrackingState(): TrackingState = sessionManager.trackingState.value

        override fun isTrackingServiceAlive(): Boolean = TrackingForegroundService.isServiceRunning

        override fun readinessStatus(): TripReadinessStatus {
            val status = systemHealthMonitor.getPermissionAndSystemStatus()
            return TripReadinessStatus(
                hasLocationPermission = status.hasFineLocation,
                hasBackgroundLocation = status.hasBackgroundLocation,
                hasNotifications = status.hasNotifications,
                isGpsEnabled = status.isGpsEnabled,
            )
        }

        override fun startTrackingService(destinationId: Long): ServiceStartOutcome {
            return try {
                sessionManager.startTrackingService(context, destinationId)
                ServiceStartOutcome.STARTED
            } catch (sec: SecurityException) {
                ServiceStartOutcome.BLOCKED_BACKGROUND_RESTRICTION
            } catch (e: Exception) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    e is android.app.ForegroundServiceStartNotAllowedException
                ) {
                    ServiceStartOutcome.BLOCKED_BACKGROUND_RESTRICTION
                } else {
                    ServiceStartOutcome.BLOCKED_BACKGROUND_RESTRICTION
                }
            }
        }

        override fun stopTrackingService() {
            runCatching {
                sessionManager.stopTrackingService(context)
            }
            geofenceManager.unregisterBackupGeofence()
            watchdogScheduler.cancelWatchdog()
        }
    }

@Singleton
class LauncherShortcutManager
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val destinationRepository: DestinationRepository,
        private val settingsRepository: SettingsRepository,
    ) {
        suspend fun syncTopFavoriteShortcuts() {
            val favorites = destinationRepository.observeFavorites().first().take(MAX_SHORTCUTS)
            val language = settingsRepository.settings.first().language
            val localized = context.localizedFor(language)

            val shortcuts =
                favorites.mapIndexed { index, fav ->
                    buildShortcutInfo(localized, fav, rank = index)
                }

            runCatching {
                ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts)
            }
        }

        private fun buildShortcutInfo(
            localizedContext: Context,
            destination: Destination,
            rank: Int,
        ): ShortcutInfoCompat {
            val shortLabel =
                (destination.favoriteLabel?.takeIf { it.isNotBlank() } ?: destination.name).take(22)
            val longLabel = localizedContext.getString(R.string.shortcut_long_label, shortLabel)
            val intent =
                Intent(context, MainActivity::class.java).apply {
                    action = ACTION_SHORTCUT_START_TRIP
                    putExtra(EXTRA_DESTINATION_ID, destination.id)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }

            return ShortcutInfoCompat.Builder(context, "fav_${destination.id}")
                .setShortLabel(shortLabel)
                .setLongLabel(longLabel)
                .setRank(rank)
                .setIcon(IconCompat.createWithResource(context, R.drawable.ic_tile_bus))
                .setIntent(intent)
                .build()
        }

        companion object {
            private const val MAX_SHORTCUTS = 3
            const val ACTION_SHORTCUT_START_TRIP = "com.destinationalarm.app.action.QUICK_START_TRIP"
            const val EXTRA_DESTINATION_ID = "extra_quick_destination_id"
        }
    }

@Singleton
class AndroidQuickAccessSyncGateway
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val launcherShortcutManager: LauncherShortcutManager,
    ) : QuickAccessSyncGateway {
        override suspend fun refreshQuickAccessSurfaces() {
            runCatching { NearByGlanceWidget().updateAll(context) }
            runCatching {
                TileService.requestListeningState(
                    context,
                    ComponentName(context, TripQuickSettingsTileService::class.java),
                )
            }
            launcherShortcutManager.syncTopFavoriteShortcuts()
        }
    }
