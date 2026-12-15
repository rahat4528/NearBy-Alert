package com.destinationalarm.app.domain.model

data class Destination(
    val id: Long = 0L,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Int = DEFAULT_RADIUS_METERS,
    val isFavorite: Boolean = false,
    val favoriteLabel: String? = null,
    val isActiveAlarm: Boolean = false,
    val lastUsedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
) {
    val geoPoint: GeoPoint
        get() = GeoPoint(latitude, longitude)

    companion object {
        const val MIN_RADIUS_METERS = 10
        const val MAX_RADIUS_METERS = 20_000
        const val DEFAULT_RADIUS_METERS = 500
    }
}
