package com.destinationalarm.app.domain.util

import com.destinationalarm.app.domain.model.DistanceUnit
import com.destinationalarm.app.domain.model.GeoPoint
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DistanceCalculatorTest {
    private val farmgate = GeoPoint(23.7561, 90.3872)
    private val shahbagh = GeoPoint(23.7389, 90.3958)
    private val uttaraHouseBuilding = GeoPoint(23.8759, 90.3996)
    private val motijheel = GeoPoint(23.7289, 90.4193)

    @Test
    fun `haversine returns zero for identical coordinates`() {
        val distance = DistanceCalculator.haversineDistanceMeters(farmgate, farmgate)
        assertThat(distance).isEqualTo(0.0)
    }

    @Test
    fun `haversine computes accurate straight-line Dhaka distance Farmgate to Shahbagh`() {
        val distance = DistanceCalculator.haversineDistanceMeters(farmgate, shahbagh)
        // Expected straight-line distance is ~2.1 km (2050m - 2150m)
        assertThat(distance).isWithin(100.0).of(2100.0)
    }

    @Test
    fun `haversine computes accurate long corridor distance Uttara to Motijheel`() {
        val distance = DistanceCalculator.haversineDistanceMeters(uttaraHouseBuilding, motijheel)
        // Straight-line north-south Dhaka span ~16.4 km
        assertThat(distance).isWithin(400.0).of(16460.0)
    }

    @Test
    fun `isInsideRadius returns true at exact boundary and inside`() {
        val nearFarmgate = GeoPoint(23.7580, 90.3872) // ~211 m north of Farmgate
        val distance = DistanceCalculator.haversineDistanceMeters(nearFarmgate, farmgate)

        assertThat(DistanceCalculator.isInsideRadius(nearFarmgate, farmgate, 300)).isTrue()
        assertThat(DistanceCalculator.isInsideRadius(nearFarmgate, farmgate, 100)).isFalse()
        assertThat(
            DistanceCalculator.isInsideRadius(nearFarmgate, farmgate, distance.toInt() + 1),
        ).isTrue()
    }

    @Test
    fun `isInsidePreWarningRadius triggers only between 1x and 2x radius`() {
        // ~400m from Farmgate
        val approachingPoint = GeoPoint(23.7597, 90.3872)
        // Radius = 300m -> pre-warning window is (300m, 600m]
        assertThat(
            DistanceCalculator.isInsidePreWarningRadius(approachingPoint, farmgate, 300),
        ).isTrue()

        // Radius = 500m -> already inside primary radius, so pre-warning is false
        assertThat(
            DistanceCalculator.isInsidePreWarningRadius(approachingPoint, farmgate, 500),
        ).isFalse()

        // Radius = 100m -> 400m is beyond 2x (200m), so pre-warning is false
        assertThat(
            DistanceCalculator.isInsidePreWarningRadius(approachingPoint, farmgate, 100),
        ).isFalse()
    }

    @Test
    fun `clampRadiusMeters enforces 10m minimum and 20km maximum`() {
        assertThat(DistanceCalculator.clampRadiusMeters(0)).isEqualTo(10)
        assertThat(DistanceCalculator.clampRadiusMeters(5)).isEqualTo(10)
        assertThat(DistanceCalculator.clampRadiusMeters(500)).isEqualTo(500)
        assertThat(DistanceCalculator.clampRadiusMeters(25_000)).isEqualTo(20_000)
    }

    @Test
    fun `formatDistance respects metric units`() {
        assertThat(DistanceCalculator.formatDistance(-10.0, DistanceUnit.AUTO_METRIC))
            .isEqualTo("0 m")
        assertThat(DistanceCalculator.formatDistance(450.0, DistanceUnit.AUTO_METRIC))
            .isEqualTo("450 m")
        assertThat(DistanceCalculator.formatDistance(2300.0, DistanceUnit.AUTO_METRIC))
            .isEqualTo("2.3 km")
        assertThat(DistanceCalculator.formatDistance(12345.0, DistanceUnit.AUTO_METRIC))
            .isEqualTo("12.3 km")
        assertThat(DistanceCalculator.formatDistance(2300.0, DistanceUnit.METERS_ONLY))
            .isEqualTo("2300 m")
        assertThat(DistanceCalculator.formatDistance(500.0, DistanceUnit.KILOMETERS_ONLY))
            .isEqualTo("0.50 km")
    }

    @Test
    fun `formatRadiusLabel and formatCoordinates handle all distance units and clamps`() {
        assertThat(DistanceCalculator.formatRadiusLabel(5, DistanceUnit.AUTO_METRIC)).isEqualTo("10 m")
        assertThat(DistanceCalculator.formatRadiusLabel(300, DistanceUnit.AUTO_METRIC)).isEqualTo("300 m")
        assertThat(DistanceCalculator.formatRadiusLabel(1000, DistanceUnit.AUTO_METRIC)).isEqualTo("1 km")
        assertThat(DistanceCalculator.formatRadiusLabel(1500, DistanceUnit.AUTO_METRIC)).isEqualTo("1.5 km")
        assertThat(DistanceCalculator.formatRadiusLabel(1500, DistanceUnit.METERS_ONLY)).isEqualTo("1500 m")
        assertThat(DistanceCalculator.formatRadiusLabel(1500, DistanceUnit.KILOMETERS_ONLY)).isEqualTo("1.50 km")
        assertThat(DistanceCalculator.formatCoordinates(23.7561, 90.3872)).isEqualTo("23.75610, 90.38720")
    }
}
