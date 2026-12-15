package com.destinationalarm.app.domain.tracking

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class BackupGeofencePolicyTest {
    @Test
    fun `geofence radius clamps to at least 150m and preserves larger radii`() {
        assertThat(BackupGeofencePolicy.geofenceRadiusMeters(10)).isEqualTo(150)
        assertThat(BackupGeofencePolicy.geofenceRadiusMeters(50)).isEqualTo(150)
        assertThat(BackupGeofencePolicy.geofenceRadiusMeters(99)).isEqualTo(150)
        assertThat(BackupGeofencePolicy.geofenceRadiusMeters(100)).isEqualTo(150)
        assertThat(BackupGeofencePolicy.geofenceRadiusMeters(149)).isEqualTo(150)
        assertThat(BackupGeofencePolicy.geofenceRadiusMeters(150)).isEqualTo(150)
        assertThat(BackupGeofencePolicy.geofenceRadiusMeters(300)).isEqualTo(300)
        assertThat(BackupGeofencePolicy.geofenceRadiusMeters(500)).isEqualTo(500)
        assertThat(BackupGeofencePolicy.geofenceRadiusMeters(20_000)).isEqualTo(20_000)
        assertThat(BackupGeofencePolicy.geofenceRadiusMeters(35_000)).isEqualTo(20_000)
    }

    @Test
    fun `small radius under 100m boosts tracking and avoids final alarm on geofence entry`() {
        listOf(10, 25, 50, 99).forEach { radius ->
            assertThat(BackupGeofencePolicy.isSmallRadius(radius)).isTrue()
            assertThat(BackupGeofencePolicy.entryAction(radius))
                .isEqualTo(GeofenceEntryAction.BOOST_TRACKING_AND_APPROACHING)
        }
    }

    @Test
    fun `radii 100m or greater preserve backup final alarm behavior`() {
        listOf(100, 150, 300, 500, 1_000, 5_000).forEach { radius ->
            assertThat(BackupGeofencePolicy.isSmallRadius(radius)).isFalse()
            assertThat(BackupGeofencePolicy.entryAction(radius))
                .isEqualTo(GeofenceEntryAction.FINAL_ALARM_BACKUP)
        }
    }
}
