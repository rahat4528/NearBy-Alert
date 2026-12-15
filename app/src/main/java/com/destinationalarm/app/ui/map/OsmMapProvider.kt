package com.destinationalarm.app.ui.map

import android.graphics.DashPathEffect
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.destinationalarm.app.domain.model.GeoPoint
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.Polyline
import android.graphics.Color as AndroidColor
import org.osmdroid.util.GeoPoint as OsmGeoPoint

object OsmMapProvider : MapProvider {
    override val id: String = "osm"
    override val displayName: String = "OpenStreetMap (Free)"

    @Composable
    override fun RenderMap(
        modifier: Modifier,
        state: MapViewportState,
        onMapClick: ((GeoPoint) -> Unit)?,
    ) {
        val context = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current
        val currentOnMapClick by rememberUpdatedState(onMapClick)

        val mapView =
            remember {
                MapView(context).apply {
                    setTileSource(TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    controller.setZoom(zoomForRadius(state.radiusMeters).toDouble())
                    controller.setCenter(
                        OsmGeoPoint(state.cameraTarget.latitude, state.cameraTarget.longitude),
                    )
                }
            }

        DisposableEffect(lifecycleOwner, mapView) {
            val observer =
                LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> mapView.onResume()
                        Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                        else -> Unit
                    }
                }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                mapView.onDetach()
            }
        }

        LaunchedEffect(state.cameraMoveVersion) {
            if (state.cameraMoveVersion > 0) {
                mapView.controller.animateTo(
                    OsmGeoPoint(state.cameraTarget.latitude, state.cameraTarget.longitude),
                    zoomForRadius(state.radiusMeters).toDouble(),
                    500L,
                )
            }
        }

        AndroidView(
            modifier = modifier.fillMaxSize(),
            factory = { mapView },
            update = { view ->
                view.overlays.clear()

                if (currentOnMapClick != null) {
                    val eventsOverlay =
                        MapEventsOverlay(
                            object : MapEventsReceiver {
                                override fun singleTapConfirmedHelper(p: OsmGeoPoint?): Boolean {
                                    p?.let { currentOnMapClick?.invoke(GeoPoint(it.latitude, it.longitude)) }
                                    return true
                                }

                                override fun longPressHelper(p: OsmGeoPoint?): Boolean {
                                    p?.let { currentOnMapClick?.invoke(GeoPoint(it.latitude, it.longitude)) }
                                    return true
                                }
                            },
                        )
                    view.overlays.add(eventsOverlay)
                }

                val pin = state.pinnedLocation
                val user = state.userLocation

                if (state.showUserDestinationLine && pin != null && user != null) {
                    val line =
                        Polyline(view).apply {
                            setPoints(
                                listOf(
                                    OsmGeoPoint(user.latitude, user.longitude),
                                    OsmGeoPoint(pin.latitude, pin.longitude),
                                ),
                            )
                            outlinePaint.color = AndroidColor.rgb(255, 179, 0)
                            outlinePaint.strokeWidth = 7f
                            outlinePaint.pathEffect = DashPathEffect(floatArrayOf(20f, 14f), 0f)
                        }
                    view.overlays.add(line)
                }

                if (pin != null) {
                    val osmCenter = OsmGeoPoint(pin.latitude, pin.longitude)
                    val circle =
                        Polygon(view).apply {
                            points = Polygon.pointsAsCircle(osmCenter, state.radiusMeters.toDouble())
                            fillPaint.color = AndroidColor.argb(48, 13, 71, 161)
                            outlinePaint.color = AndroidColor.rgb(13, 71, 161)
                            outlinePaint.strokeWidth = 5f
                        }
                    view.overlays.add(circle)

                    val marker =
                        Marker(view).apply {
                            position = osmCenter
                            title = state.pinnedTitle.ifBlank { "Destination Stop" }
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        }
                    view.overlays.add(marker)
                }

                if (user != null) {
                    val userMarker =
                        Marker(view).apply {
                            position = OsmGeoPoint(user.latitude, user.longitude)
                            title = "You (Current Bus Position)"
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        }
                    view.overlays.add(userMarker)
                }

                view.invalidate()
            },
        )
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
