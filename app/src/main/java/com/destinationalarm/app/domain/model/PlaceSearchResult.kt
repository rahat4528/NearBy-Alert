package com.destinationalarm.app.domain.model

enum class PlaceSource {
    COMMUNITY_STOP,
    GOOGLE_PLACES,
    OSM_NOMINATIM,
    OFFLINE_DHAKA_PRESET,
    DEVICE_GEOCODER,
}

data class PlaceSearchResult(
    val id: String,
    val name: String,
    val address: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val source: PlaceSource,
    val communityStopId: String? = null,
)
