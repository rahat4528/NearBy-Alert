package com.destinationalarm.app.ui.map

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.destinationalarm.app.domain.model.GeoPoint
import com.destinationalarm.app.domain.model.MapProviderPreference

data class MapViewportState(
    val cameraTarget: GeoPoint,
    val cameraMoveVersion: Int,
    val pinnedLocation: GeoPoint? = null,
    val pinnedTitle: String = "",
    val radiusMeters: Int = 500,
    val userLocation: GeoPoint? = null,
    val showUserDestinationLine: Boolean = false,
    val hasLocationPermission: Boolean = false,
)

/**
 * Abstraction over map rendering engines so OpenStreetMap (OSMDroid) is the default
 * zero-billing provider while Google Maps can be swapped in via settings/DI.
 */
interface MapProvider {
    val id: String
    val displayName: String

    @Composable
    fun RenderMap(
        modifier: Modifier,
        state: MapViewportState,
        onMapClick: ((GeoPoint) -> Unit)?,
    )
}

object MapProviderResolver {
    fun isGoogleMapsAvailable(
        buildFlagEnabled: Boolean,
        hasGoogleMapsKey: Boolean,
    ): Boolean = buildFlagEnabled && hasGoogleMapsKey

    fun resolve(
        preference: MapProviderPreference,
        hasGoogleMapsKey: Boolean,
        buildFlagEnabled: Boolean = true,
    ): MapProvider =
        when (preference) {
            MapProviderPreference.GOOGLE_MAPS -> {
                if (isGoogleMapsAvailable(buildFlagEnabled, hasGoogleMapsKey)) {
                    GoogleMapProvider
                } else {
                    OsmMapProvider
                }
            }
            MapProviderPreference.OPEN_STREET_MAP,
            MapProviderPreference.AUTO,
            -> OsmMapProvider
        }
}
