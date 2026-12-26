package com.destinationalarm.app.domain.util

import com.destinationalarm.app.domain.model.Destination
import com.destinationalarm.app.domain.model.DistanceUnit
import com.destinationalarm.app.domain.model.GeoPoint
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure Kotlin distance and radius utilities using the Haversine formula.
 * Independent of road routes so detours or sudden bus route changes in Dhaka
 * never prevent the alarm from firing.
 */
object DistanceCalculator {
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    val RADIUS_PRESETS_METERS: List<Int> = listOf(1000, 500, 300, 100, 10)

    fun haversineDistanceMeters(
        origin: GeoPoint,
        target: GeoPoint,
    ): Double =
        haversineDistanceMeters(
            lat1 = origin.latitude,
            lon1 = origin.longitude,
            lat2 = target.latitude,
            lon2 = target.longitude,
        )

    fun haversineDistanceMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
    ): Double {
        if (lat1 == lat2 && lon1 == lon2) return 0.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val radLat1 = Math.toRadians(lat1)
        val radLat2 = Math.toRadians(lat2)

        val a =
            sin(dLat / 2).pow(2) +
                cos(radLat1) * cos(radLat2) * sin(dLon / 2).pow(2)
        val c = 2.0 * asin(minOf(1.0, sqrt(a)))
        return EARTH_RADIUS_METERS * c
    }

    /**
     * Shortest distance from [point] to the straight line between [start] and [end], using a local
     * flat projection around [point]. Accurate to well under 1% at city and highway scale.
     */
    fun distanceToSegmentMeters(
        point: GeoPoint,
        start: GeoPoint,
        end: GeoPoint,
    ): Double {
        val metersPerDegree = Math.toRadians(1.0) * EARTH_RADIUS_METERS
        val lonScale = metersPerDegree * cos(Math.toRadians(point.latitude))
        val ax = (start.longitude - point.longitude) * lonScale
        val ay = (start.latitude - point.latitude) * metersPerDegree
        val dx = (end.longitude - start.longitude) * lonScale
        val dy = (end.latitude - start.latitude) * metersPerDegree
        val lengthSquared = dx * dx + dy * dy
        val t = if (lengthSquared == 0.0) 0.0 else (-(ax * dx + ay * dy) / lengthSquared).coerceIn(0.0, 1.0)
        return sqrt((ax + t * dx).pow(2) + (ay + t * dy).pow(2))
    }

    fun isInsideRadius(
        current: GeoPoint,
        target: GeoPoint,
        radiusMeters: Int,
    ): Boolean {
        val distance = haversineDistanceMeters(current, target)
        return distance <= clampRadiusMeters(radiusMeters).toDouble()
    }

    fun isInsidePreWarningRadius(
        current: GeoPoint,
        target: GeoPoint,
        radiusMeters: Int,
        multiplier: Double = 2.0,
    ): Boolean {
        val clamped = clampRadiusMeters(radiusMeters)
        val distance = haversineDistanceMeters(current, target)
        return distance <= clamped * multiplier && distance > clamped
    }

    fun clampRadiusMeters(meters: Int): Int =
        meters.coerceIn(Destination.MIN_RADIUS_METERS, Destination.MAX_RADIUS_METERS)

    fun formatDistance(
        meters: Double,
        unit: DistanceUnit = DistanceUnit.AUTO_METRIC,
    ): String {
        val safeMeters = meters.coerceAtLeast(0.0)
        return when (unit) {
            DistanceUnit.METERS_ONLY -> "${safeMeters.toInt()} m"
            DistanceUnit.KILOMETERS_ONLY -> String.format(Locale.US, "%.2f km", safeMeters / 1000.0)
            DistanceUnit.AUTO_METRIC -> {
                if (safeMeters >= 1000.0) {
                    val km = safeMeters / 1000.0
                    val number =
                        if (km >= 10.0) {
                            String.format(Locale.US, "%.1f", km)
                        } else {
                            String.format(Locale.US, "%.2f", km).trimEnd('0').trimEnd('.')
                        }
                    "$number km"
                } else {
                    "${safeMeters.toInt()} m"
                }
            }
        }
    }

    fun formatRadiusLabel(
        radiusMeters: Int,
        unit: DistanceUnit = DistanceUnit.AUTO_METRIC,
    ): String {
        val clamped = clampRadiusMeters(radiusMeters)
        return when (unit) {
            DistanceUnit.METERS_ONLY -> "$clamped m"
            DistanceUnit.KILOMETERS_ONLY -> String.format(Locale.US, "%.2f km", clamped / 1000.0)
            DistanceUnit.AUTO_METRIC -> {
                if (clamped >= 1000) {
                    if (clamped % 1000 == 0) {
                        "${clamped / 1000} km"
                    } else {
                        String.format(Locale.US, "%.1f km", clamped / 1000.0)
                    }
                } else {
                    "$clamped m"
                }
            }
        }
    }

    fun formatCoordinates(
        latitude: Double,
        longitude: Double,
    ): String = String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
}
