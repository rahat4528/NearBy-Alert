package com.destinationalarm.app.domain.repository

import com.destinationalarm.app.domain.model.GeoPoint
import com.destinationalarm.app.domain.model.PlaceSearchResult

/**
 * Abstraction over geocoding and place search providers.
 * Implementations must respect provider usage limits and cache results locally.
 */
interface GeocodingProvider {
    suspend fun searchPlaces(
        query: String,
        biasLocation: GeoPoint? = null,
    ): List<PlaceSearchResult>

    suspend fun resolvePlaceCoordinates(place: PlaceSearchResult): PlaceSearchResult

    suspend fun reverseGeocode(point: GeoPoint): Pair<String, String>
}
