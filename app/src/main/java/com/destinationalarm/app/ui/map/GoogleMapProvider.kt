package com.destinationalarm.app.ui.map

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.destinationalarm.app.domain.model.GeoPoint
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.Dash
import com.google.android.gms.maps.model.Gap
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState

object GoogleMapProvider : MapProvider {
    override val id: String = "google"
    override val displayName: String = "Google Maps"

    @Composable
    override fun RenderMap(
        modifier: Modifier,
        state: MapViewportState,
        onMapClick: ((GeoPoint) -> Unit)?,
    ) {
        val cameraPositionState =
            rememberCameraPositionState {
                position =
                    CameraPosition.fromLatLngZoom(
                        LatLng(state.cameraTarget.latitude, state.cameraTarget.longitude),
                        zoomForRadius(state.radiusMeters),
                    )
            }

        LaunchedEffect(state.cameraMoveVersion) {
            if (state.cameraMoveVersion > 0) {
                cameraPositionState.animate(
                    CameraUpdateFactory.newLatLngZoom(
                        LatLng(state.cameraTarget.latitude, state.cameraTarget.longitude),
                        zoomForRadius(state.radiusMeters),
                    ),
                )
            }
        }

        val strokeColor = MaterialTheme.colorScheme.primary
        val fillColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)

        GoogleMap(
            modifier = modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            properties =
                MapProperties(
                    isMyLocationEnabled = state.hasLocationPermission,
                ),
            uiSettings =
                MapUiSettings(
                    myLocationButtonEnabled = false,
                    zoomControlsEnabled = false,
                    compassEnabled = true,
                ),
            onMapClick = { latLng ->
                onMapClick?.invoke(GeoPoint(latLng.latitude, latLng.longitude))
            },
            onMapLongClick = { latLng ->
                onMapClick?.invoke(GeoPoint(latLng.latitude, latLng.longitude))
            },
        ) {
            val pin = state.pinnedLocation
            val user = state.userLocation

            if (state.showUserDestinationLine && pin != null && user != null) {
                Polyline(
                    points =
                        listOf(
                            LatLng(user.latitude, user.longitude),
                            LatLng(pin.latitude, pin.longitude),
                        ),
                    color = Color(0xFFFFB300),
                    width = 8f,
                    pattern = listOf(Dash(24f), Gap(14f)),
                )
            }

            if (pin != null) {
                val latLng = LatLng(pin.latitude, pin.longitude)
                val pinMarkerState = remember(latLng) { MarkerState(position = latLng) }
                Marker(
                    state = pinMarkerState,
                    title = state.pinnedTitle.ifBlank { "Destination Stop" },
                )
                Circle(
                    center = latLng,
                    radius = state.radiusMeters.toDouble(),
                    strokeColor = strokeColor,
                    strokeWidth = 5f,
                    fillColor = fillColor,
                )
            }

            if (user != null) {
                val userLatLng = LatLng(user.latitude, user.longitude)
                val userMarkerState = remember(userLatLng) { MarkerState(position = userLatLng) }
                Marker(
                    state = userMarkerState,
                    title = "Current Position",
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE),
                )
            }
        }
    }

    private fun zoomForRadius(radiusMeters: Int): Float =
        when {
            radiusMeters <= 100 -> 16.5f
            radiusMeters <= 500 -> 15.0f
            radiusMeters <= 1500 -> 13.8f
            radiusMeters <= 5000 -> 12.2f
            radiusMeters <= 10000 -> 11.0f
            else -> 10.0f
        }
}
