package com.destinationalarm.app.domain.trip

import com.destinationalarm.app.domain.model.Destination
import com.destinationalarm.app.domain.tracking.EtaCalculator
import com.destinationalarm.app.domain.tracking.TrackingStatus
import com.destinationalarm.app.domain.util.DistanceCalculator

enum class WidgetSizeBucket {
    SMALL,
    MEDIUM,
}

enum class WidgetDisplayMode {
    PERMISSIONS_MISSING,
    GPS_DISABLED,
    STALE_STOPPED_TRIP,
    ACTIVE_TRACKING,
    IDLE_FAVORITES,
    IDLE_EMPTY,
}

data class WidgetFavoriteButton(
    val destinationId: Long,
    val label: String,
)

data class WidgetUiModel(
    val mode: WidgetDisplayMode,
    val primaryTitle: String,
    val distanceText: String? = null,
    val etaText: String? = null,
    val status: TrackingStatus = TrackingStatus.IDLE,
    val activeDestinationId: Long? = null,
    val favorites: List<WidgetFavoriteButton> = emptyList(),
)

/**
 * Pure Kotlin mapper translating reconciled [QuickTripSnapshot] into responsive
 * Home-Screen Widget UI models for Small & Medium Glance size buckets.
 */
object GlanceWidgetStateMapper {
    fun map(
        snapshot: QuickTripSnapshot,
        sizeBucket: WidgetSizeBucket,
    ): WidgetUiModel {
        if (snapshot.permissionsMissing) {
            return WidgetUiModel(
                mode = WidgetDisplayMode.PERMISSIONS_MISSING,
                primaryTitle = snapshot.activeDestination?.name.orEmpty(),
            )
        }

        if (snapshot.gpsDisabled && !snapshot.isTracking) {
            return WidgetUiModel(
                mode = WidgetDisplayMode.GPS_DISABLED,
                primaryTitle = snapshot.activeDestination?.name.orEmpty(),
            )
        }

        if (snapshot.isTracking && snapshot.activeDestination != null) {
            val formattedDistance =
                snapshot.remainingDistanceMeters?.let { meters ->
                    DistanceCalculator.formatDistance(meters, snapshot.distanceUnit)
                }
            val eta =
                snapshot.etaSeconds?.let { sec ->
                    EtaCalculator.formatEta(sec)
                }
            return WidgetUiModel(
                mode = WidgetDisplayMode.ACTIVE_TRACKING,
                primaryTitle = snapshot.activeDestination.name,
                distanceText = formattedDistance,
                etaText = eta,
                status = snapshot.status,
                activeDestinationId = snapshot.activeDestination.id,
            )
        }

        if (snapshot.hasStaleStoppedTrip && snapshot.activeDestination != null) {
            return WidgetUiModel(
                mode = WidgetDisplayMode.STALE_STOPPED_TRIP,
                primaryTitle = snapshot.activeDestination.name,
                activeDestinationId = snapshot.activeDestination.id,
                favorites = mapFavorites(snapshot.topFavorites, sizeBucket),
            )
        }

        val buttons = mapFavorites(snapshot.topFavorites, sizeBucket)
        return if (buttons.isEmpty()) {
            WidgetUiModel(
                mode = WidgetDisplayMode.IDLE_EMPTY,
                primaryTitle = "",
            )
        } else {
            WidgetUiModel(
                mode = WidgetDisplayMode.IDLE_FAVORITES,
                primaryTitle = "",
                favorites = buttons,
            )
        }
    }

    private fun mapFavorites(
        favorites: List<Destination>,
        sizeBucket: WidgetSizeBucket,
    ): List<WidgetFavoriteButton> {
        val maxButtons = if (sizeBucket == WidgetSizeBucket.SMALL) 2 else 3
        return favorites.take(maxButtons).map { fav ->
            WidgetFavoriteButton(
                destinationId = fav.id,
                label = fav.favoriteLabel?.takeIf { it.isNotBlank() } ?: fav.name,
            )
        }
    }
}
