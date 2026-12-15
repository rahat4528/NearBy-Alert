package com.destinationalarm.app.domain.trip

import com.destinationalarm.app.domain.model.Destination
import com.destinationalarm.app.domain.model.DistanceUnit
import com.destinationalarm.app.domain.tracking.TrackingStatus
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class GlanceWidgetStateMapperTest {
    private val favs =
        listOf(
            Destination(
                id = 1L,
                name = "Uttara",
                address = "",
                latitude = 23.87,
                longitude = 90.39,
                favoriteLabel = "Home",
            ),
            Destination(
                id = 2L,
                name = "Karwan Bazar",
                address = "",
                latitude = 23.75,
                longitude = 90.39,
                favoriteLabel = "Office",
            ),
            Destination(
                id = 3L,
                name = "BUET",
                address = "",
                latitude = 23.72,
                longitude = 90.39,
                favoriteLabel = "University",
            ),
        )

    private fun snapshot(
        isTracking: Boolean = false,
        hasStaleStoppedTrip: Boolean = false,
        permissionsMissing: Boolean = false,
        gpsDisabled: Boolean = false,
    ) = QuickTripSnapshot(
        isTracking = isTracking,
        hasStaleStoppedTrip = hasStaleStoppedTrip,
        activeDestination = favs.first(),
        remainingDistanceMeters = 1_450.0,
        etaSeconds = 180L,
        status = if (isTracking) TrackingStatus.APPROACHING else TrackingStatus.IDLE,
        topFavorites = favs,
        permissionsMissing = permissionsMissing,
        gpsDisabled = gpsDisabled,
        distanceUnit = DistanceUnit.AUTO_METRIC,
    )

    @Test
    fun `maps idle favorites to max 2 buttons on small widget and 3 buttons on medium widget`() {
        val small = GlanceWidgetStateMapper.map(snapshot(), WidgetSizeBucket.SMALL)
        assertThat(small.mode).isEqualTo(WidgetDisplayMode.IDLE_FAVORITES)
        assertThat(small.favorites.map { it.label }).containsExactly("Home", "Office").inOrder()

        val medium = GlanceWidgetStateMapper.map(snapshot(), WidgetSizeBucket.MEDIUM)
        assertThat(medium.mode).isEqualTo(WidgetDisplayMode.IDLE_FAVORITES)
        assertThat(medium.favorites.map { it.label }).containsExactly("Home", "Office", "University").inOrder()
    }

    @Test
    fun `maps active tracking with formatted distance, eta, and status`() {
        val active = GlanceWidgetStateMapper.map(snapshot(isTracking = true), WidgetSizeBucket.MEDIUM)
        assertThat(active.mode).isEqualTo(WidgetDisplayMode.ACTIVE_TRACKING)
        assertThat(active.primaryTitle).isEqualTo("Uttara")
        assertThat(active.distanceText).isEqualTo("1.45 km")
        assertThat(active.status).isEqualTo(TrackingStatus.APPROACHING)
    }

    @Test
    fun `prioritizes missing permissions over idle or stale states`() {
        val noPerm = GlanceWidgetStateMapper.map(snapshot(permissionsMissing = true), WidgetSizeBucket.SMALL)
        assertThat(noPerm.mode).isEqualTo(WidgetDisplayMode.PERMISSIONS_MISSING)

        val stale = GlanceWidgetStateMapper.map(snapshot(hasStaleStoppedTrip = true), WidgetSizeBucket.SMALL)
        assertThat(stale.mode).isEqualTo(WidgetDisplayMode.STALE_STOPPED_TRIP)
        assertThat(stale.primaryTitle).isEqualTo("Uttara")
    }
}
