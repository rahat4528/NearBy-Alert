package com.destinationalarm.app.domain.tracking

import com.destinationalarm.app.domain.util.DistanceCalculator

enum class GeofenceEntryAction {
    FINAL_ALARM_BACKUP,
    BOOST_TRACKING_AND_APPROACHING,
}

/**
 * Pure Kotlin Play Services backup geofence policy:
 * - Play Services geofences are registered at max(selectedRadius, 150 m) for reliability.
 * - For radii >= 100 m, geofence entry acts as an independent final-alarm backup.
 * - For small radii (< 100 m), geofence entry must NOT trigger the final alarm prematurely;
 *   instead it fires the approaching alert and boosts/restarts live GPS tracking in high accuracy.
 */
object BackupGeofencePolicy {
    const val SMALL_RADIUS_THRESHOLD_METERS = 100
    const val MIN_PLAY_SERVICES_GEOFENCE_METERS = 150

    fun isSmallRadius(selectedRadiusMeters: Int): Boolean =
        DistanceCalculator.clampRadiusMeters(selectedRadiusMeters) < SMALL_RADIUS_THRESHOLD_METERS

    fun geofenceRadiusMeters(selectedRadiusMeters: Int): Int =
        maxOf(
            DistanceCalculator.clampRadiusMeters(selectedRadiusMeters),
            MIN_PLAY_SERVICES_GEOFENCE_METERS,
        )

    fun entryAction(selectedRadiusMeters: Int): GeofenceEntryAction =
        if (isSmallRadius(selectedRadiusMeters)) {
            GeofenceEntryAction.BOOST_TRACKING_AND_APPROACHING
        } else {
            GeofenceEntryAction.FINAL_ALARM_BACKUP
        }
}
