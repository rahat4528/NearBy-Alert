package com.destinationalarm.app.domain.model

data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
) {
    companion object {
        /** Central Dhaka (Shahbagh / Motijheel corridor) default map center. */
        val DHAKA_CENTER = GeoPoint(latitude = 23.8103, longitude = 90.4125)
    }
}
