package com.destinationalarm.app.data.repository

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import com.destinationalarm.app.BuildConfig
import com.destinationalarm.app.data.remote.DhakaOfflineHubs
import com.destinationalarm.app.domain.model.GeoPoint
import com.destinationalarm.app.domain.model.MapProviderPreference
import com.destinationalarm.app.domain.model.PlaceSearchResult
import com.destinationalarm.app.domain.model.PlaceSource
import com.destinationalarm.app.domain.repository.PlaceSearchRepository
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.domain.util.DistanceCalculator
import com.google.android.gms.maps.model.LatLng
import com.google.android.libraries.places.api.Places
import com.google.android.libraries.places.api.model.AutocompleteSessionToken
import com.google.android.libraries.places.api.model.Place
import com.google.android.libraries.places.api.model.RectangularBounds
import com.google.android.libraries.places.api.net.FetchPlaceRequest
import com.google.android.libraries.places.api.net.FindAutocompletePredictionsRequest
import com.google.android.libraries.places.api.net.PlacesClient
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class CompositePlaceSearchRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val okHttpClient: OkHttpClient
) : PlaceSearchRepository {

    private var sessionToken: AutocompleteSessionToken? = null

    private fun getOrCreatePlacesClient(): PlacesClient? {
        val apiKey = BuildConfig.MAPS_API_KEY
        if (apiKey.isBlank()) return null
        return runCatching {
            if (!Places.isInitialized()) {
                Places.initializeWithNewPlacesApiEnabled(context, apiKey)
            }
            Places.createClient(context)
        }.getOrNull()
    }

    override suspend fun searchPlaces(
        query: String,
        biasLocation: GeoPoint?
    ): List<PlaceSearchResult> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return@withContext DhakaOfflineHubs.search("")
        }

        val offlineMatches = DhakaOfflineHubs.search(trimmed)
        val pref = settingsRepository.settings.first().mapProvider
        val shouldTryGoogle = BuildConfig.MAPS_API_KEY.isNotBlank() &&
            pref != MapProviderPreference.OPEN_STREET_MAP

        val remoteResults = if (shouldTryGoogle) {
            searchGooglePlaces(trimmed, biasLocation)
                .ifEmpty { searchNominatim(trimmed) }
        } else {
            searchNominatim(trimmed)
        }

        (remoteResults + offlineMatches).distinctBy {
            "${it.name.lowercase()}|${it.address.lowercase().take(24)}"
        }
    }

    override suspend fun resolvePlaceCoordinates(place: PlaceSearchResult): PlaceSearchResult =
        withContext(Dispatchers.IO) {
            if (place.latitude != null && place.longitude != null) {
                return@withContext place
            }
            if (place.source != PlaceSource.GOOGLE_PLACES) {
                return@withContext place
            }

            val client = getOrCreatePlacesClient() ?: return@withContext place
            val fields = listOf(
                Place.Field.ID,
                Place.Field.DISPLAY_NAME,
                Place.Field.FORMATTED_ADDRESS,
                Place.Field.LOCATION
            )
            val request = FetchPlaceRequest.builder(place.id, fields)
                .setSessionToken(sessionToken)
                .build()

            val response = runCatching { client.fetchPlace(request).await() }.getOrNull()
            sessionToken = null
            val resolved = response?.place
            val location = resolved?.location
            if (location != null) {
                place.copy(
                    name = resolved.displayName ?: place.name,
                    address = resolved.formattedAddress ?: place.address,
                    latitude = location.latitude,
                    longitude = location.longitude
                )
            } else {
                place
            }
        }

    override suspend fun reverseGeocode(point: GeoPoint): Pair<String, String> =
        withContext(Dispatchers.IO) {
            val deviceResult = reverseWithDeviceGeocoder(point)
            if (deviceResult != null) return@withContext deviceResult

            val nominatimResult = reverseWithNominatim(point)
            if (nominatimResult != null) return@withContext nominatimResult

            val fallbackName = "Pinned Stop"
            val coords = DistanceCalculator.formatCoordinates(point.latitude, point.longitude)
            fallbackName to "Coordinates: $coords"
        }

    private suspend fun searchGooglePlaces(
        query: String,
        biasLocation: GeoPoint?
    ): List<PlaceSearchResult> {
        val client = getOrCreatePlacesClient() ?: return emptyList()
        val token = sessionToken ?: AutocompleteSessionToken.newInstance().also { sessionToken = it }
        val center = biasLocation ?: GeoPoint.DHAKA_CENTER
        val bounds = RectangularBounds.newInstance(
            LatLng(center.latitude - 0.25, center.longitude - 0.25),
            LatLng(center.latitude + 0.25, center.longitude + 0.25)
        )

        val request = FindAutocompletePredictionsRequest.builder()
            .setCountries(listOf("BD"))
            .setLocationBias(bounds)
            .setSessionToken(token)
            .setQuery(query)
            .build()

        val response = runCatching { client.findAutocompletePredictions(request).await() }
            .getOrNull() ?: return emptyList()

        return response.autocompletePredictions.map { prediction ->
            PlaceSearchResult(
                id = prediction.placeId,
                name = prediction.getPrimaryText(null).toString(),
                address = prediction.getSecondaryText(null).toString(),
                latitude = null,
                longitude = null,
                source = PlaceSource.GOOGLE_PLACES
            )
        }
    }

    private fun searchNominatim(query: String): List<PlaceSearchResult> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://nominatim.openstreetmap.org/search" +
            "?format=jsonv2&countrycodes=bd&addressdetails=1&limit=8&q=$encoded"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "DestinationAlarm-Android/1.0")
            .build()

        return runCatching {
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string() ?: return emptyList()
                val array = JSONArray(body)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        val displayName = obj.optString("display_name")
                        val name = obj.optString("name").ifBlank {
                            displayName.substringBefore(",").trim()
                        }
                        val lat = obj.optString("lat").toDoubleOrNull()
                        val lon = obj.optString("lon").toDoubleOrNull()
                        if (lat != null && lon != null) {
                            add(
                                PlaceSearchResult(
                                    id = "osm_${obj.optLong("place_id", i.toLong())}",
                                    name = name.ifBlank { "Selected Stop" },
                                    address = displayName,
                                    latitude = lat,
                                    longitude = lon,
                                    source = PlaceSource.OSM_NOMINATIM
                                )
                            )
                        }
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private suspend fun reverseWithDeviceGeocoder(point: GeoPoint): Pair<String, String>? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        val address = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine<Address?> { cont ->
                    geocoder.getFromLocation(
                        point.latitude,
                        point.longitude,
                        1,
                        object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) {
                                if (cont.isActive) cont.resume(addresses.firstOrNull())
                            }

                            override fun onError(errorMessage: String?) {
                                if (cont.isActive) cont.resume(null)
                            }
                        }
                    )
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(point.latitude, point.longitude, 1)?.firstOrNull()
            }
        }.getOrNull() ?: return null

        val fullLine = address.getAddressLine(0).orEmpty()
        val shortName = listOfNotNull(
            address.featureName?.takeIf { it != address.subThoroughfare && it.length > 2 },
            address.thoroughfare,
            address.subLocality,
            address.locality
        ).firstOrNull() ?: fullLine.substringBefore(",").ifBlank { "Pinned Stop" }

        val displayAddress = fullLine.ifBlank {
            listOfNotNull(address.subLocality, address.locality, address.countryName)
                .joinToString(", ")
        }
        return shortName to displayAddress
    }

    private fun reverseWithNominatim(point: GeoPoint): Pair<String, String>? {
        val url = "https://nominatim.openstreetmap.org/reverse" +
            "?format=jsonv2&lat=${point.latitude}&lon=${point.longitude}"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "DestinationAlarm-Android/1.0")
            .build()

        return runCatching {
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                val obj = JSONObject(body)
                val displayName = obj.optString("display_name")
                val name = obj.optString("name").ifBlank {
                    displayName.substringBefore(",").trim().ifBlank { "Pinned Stop" }
                }
                if (displayName.isBlank()) null else name to displayName
            }
        }.getOrNull()
    }
}
