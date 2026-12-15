package com.destinationalarm.app.data.repository

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import com.destinationalarm.app.BuildConfig
import com.destinationalarm.app.data.local.dao.GeocodingCacheDao
import com.destinationalarm.app.data.local.entity.CachedGeocodeEntity
import com.destinationalarm.app.data.remote.DhakaOfflineHubs
import com.destinationalarm.app.domain.model.AppLanguage
import com.destinationalarm.app.domain.model.GeoPoint
import com.destinationalarm.app.domain.model.MapProviderPreference
import com.destinationalarm.app.domain.model.PlaceSearchResult
import com.destinationalarm.app.domain.model.PlaceSource
import com.destinationalarm.app.domain.repository.GeocodingProvider
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.domain.repository.StopRepository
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
class CompositeGeocodingProvider
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val settingsRepository: SettingsRepository,
        private val cacheDao: GeocodingCacheDao,
        private val okHttpClient: OkHttpClient,
        private val stopRepository: StopRepository,
    ) : GeocodingProvider {
        private var sessionToken: AutocompleteSessionToken? = null
        private val nominatimMutex = Mutex()
        private var lastNominatimRequestMs = 0L

        private fun isGoogleEnabled(): Boolean = BuildConfig.ENABLE_GOOGLE_MAPS && BuildConfig.MAPS_API_KEY.isNotBlank()

        private fun getOrCreatePlacesClient(): PlacesClient? {
            if (!isGoogleEnabled()) return null
            return runCatching {
                if (!Places.isInitialized()) {
                    Places.initializeWithNewPlacesApiEnabled(context, BuildConfig.MAPS_API_KEY)
                }
                Places.createClient(context)
            }.getOrNull()
        }

        override suspend fun searchPlaces(
            query: String,
            biasLocation: GeoPoint?,
        ): List<PlaceSearchResult> =
            withContext(Dispatchers.IO) {
                val trimmed = query.trim()
                val currentSettings = settingsRepository.settings.first()
                val preferBangla = currentSettings.language == AppLanguage.BANGLA
                val communityMatches =
                    stopRepository.searchCachedStops(trimmed).map { stop ->
                        val statusTag =
                            if (stop.status.name == "APPROVED") {
                                "Approved • ${stop.confirmCount}✓"
                            } else {
                                "Pending • ${stop.confirmCount}✓"
                            }
                        PlaceSearchResult(
                            id = "community:${stop.id}",
                            name = stop.displayName(preferBangla = preferBangla),
                            address = "$statusTag • ${
                                DistanceCalculator.formatCoordinates(stop.latitude, stop.longitude)
                            }",
                            latitude = stop.latitude,
                            longitude = stop.longitude,
                            source = PlaceSource.COMMUNITY_STOP,
                            communityStopId = stop.id,
                        )
                    }

                if (trimmed.isEmpty()) {
                    return@withContext (communityMatches + DhakaOfflineHubs.search("")).distinctBy { dedupeKey(it) }
                }

                val offlineMatches = DhakaOfflineHubs.search(trimmed)
                val cacheKey = "fwd:${trimmed.lowercase()}"
                val cached = readCachedSearch(cacheKey)
                if (cached != null) {
                    return@withContext (communityMatches + cached + offlineMatches).distinctBy { dedupeKey(it) }
                }

                val pref = currentSettings.mapProvider
                val shouldTryGoogle = isGoogleEnabled() && pref == MapProviderPreference.GOOGLE_MAPS

                val remoteResults =
                    if (shouldTryGoogle) {
                        searchGooglePlaces(trimmed, biasLocation)
                            .ifEmpty { searchNominatimRespectingPolicy(trimmed) }
                    } else {
                        searchNominatimRespectingPolicy(trimmed)
                    }

                if (remoteResults.isNotEmpty() && remoteResults.all { it.latitude != null && it.longitude != null }) {
                    writeCachedSearch(cacheKey, remoteResults)
                }

                (communityMatches + remoteResults + offlineMatches).distinctBy { dedupeKey(it) }
            }

        override suspend fun resolvePlaceCoordinates(place: PlaceSearchResult): PlaceSearchResult =
            withContext(Dispatchers.IO) {
                if (place.latitude != null && place.longitude != null) {
                    return@withContext place
                }
                if (place.source != PlaceSource.GOOGLE_PLACES || !isGoogleEnabled()) {
                    return@withContext place
                }

                val client = getOrCreatePlacesClient() ?: return@withContext place
                val fields =
                    listOf(
                        Place.Field.ID,
                        Place.Field.DISPLAY_NAME,
                        Place.Field.FORMATTED_ADDRESS,
                        Place.Field.LOCATION,
                    )
                val request =
                    FetchPlaceRequest.builder(place.id, fields)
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
                        longitude = location.longitude,
                    )
                } else {
                    place
                }
            }

        override suspend fun reverseGeocode(point: GeoPoint): Pair<String, String> =
            withContext(Dispatchers.IO) {
                val gridKey = String.format(Locale.US, "rev:%.4f,%.4f", point.latitude, point.longitude)
                readCachedReverse(gridKey)?.let { return@withContext it }

                val deviceResult = reverseWithDeviceGeocoder(point)
                if (deviceResult != null) {
                    writeCachedReverse(gridKey, deviceResult.first, deviceResult.second)
                    return@withContext deviceResult
                }

                val nominatimResult = reverseWithNominatimRespectingPolicy(point)
                if (nominatimResult != null) {
                    writeCachedReverse(gridKey, nominatimResult.first, nominatimResult.second)
                    return@withContext nominatimResult
                }

                val fallbackName = "Pinned Stop"
                val coords = DistanceCalculator.formatCoordinates(point.latitude, point.longitude)
                fallbackName to coords
            }

        private suspend fun searchGooglePlaces(
            query: String,
            biasLocation: GeoPoint?,
        ): List<PlaceSearchResult> {
            val client = getOrCreatePlacesClient() ?: return emptyList()
            val token = sessionToken ?: AutocompleteSessionToken.newInstance().also { sessionToken = it }
            val center = biasLocation ?: GeoPoint.DHAKA_CENTER
            val bounds =
                RectangularBounds.newInstance(
                    LatLng(center.latitude - 0.25, center.longitude - 0.25),
                    LatLng(center.latitude + 0.25, center.longitude + 0.25),
                )

            val request =
                FindAutocompletePredictionsRequest.builder()
                    .setCountries(listOf("BD"))
                    .setLocationBias(bounds)
                    .setSessionToken(token)
                    .setQuery(query)
                    .build()

            val response =
                runCatching { client.findAutocompletePredictions(request).await() }
                    .getOrNull() ?: return emptyList()

            return response.autocompletePredictions.map { prediction ->
                PlaceSearchResult(
                    id = prediction.placeId,
                    name = prediction.getPrimaryText(null).toString(),
                    address = prediction.getSecondaryText(null).toString(),
                    latitude = null,
                    longitude = null,
                    source = PlaceSource.GOOGLE_PLACES,
                )
            }
        }

        /**
         * Respects OpenStreetMap Nominatim Usage Policy:
         * - Max 1 request per second (enforced via [nominatimMutex] + 1100 ms gap).
         * - Identifying User-Agent header.
         * - Results cached in Room for 30 days.
         */
        private suspend fun searchNominatimRespectingPolicy(query: String): List<PlaceSearchResult> =
            nominatimMutex.withLock {
                throttleNominatim()
                val encoded = URLEncoder.encode(query, "UTF-8")
                val url =
                    "https://nominatim.openstreetmap.org/search" +
                        "?format=jsonv2&countrycodes=bd&addressdetails=1&limit=8&q=$encoded"
                val request =
                    Request.Builder()
                        .url(url)
                        .header("User-Agent", NOMINATIM_USER_AGENT)
                        .build()

                runCatching {
                    okHttpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) return@withLock emptyList()
                        val body = response.body?.string() ?: return@withLock emptyList()
                        val array = JSONArray(body)
                        buildList {
                            for (i in 0 until array.length()) {
                                val obj = array.getJSONObject(i)
                                val displayName = obj.optString("display_name")
                                val name =
                                    obj.optString("name").ifBlank {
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
                                            source = PlaceSource.OSM_NOMINATIM,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }.getOrDefault(emptyList())
            }

        private suspend fun reverseWithNominatimRespectingPolicy(point: GeoPoint): Pair<String, String>? =
            nominatimMutex.withLock {
                throttleNominatim()
                val url =
                    "https://nominatim.openstreetmap.org/reverse" +
                        "?format=jsonv2&lat=${point.latitude}&lon=${point.longitude}"
                val request =
                    Request.Builder()
                        .url(url)
                        .header("User-Agent", NOMINATIM_USER_AGENT)
                        .build()

                runCatching {
                    okHttpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) return@withLock null
                        val body = response.body?.string() ?: return@withLock null
                        val obj = JSONObject(body)
                        val displayName = obj.optString("display_name")
                        val name =
                            obj.optString("name").ifBlank {
                                displayName.substringBefore(",").trim().ifBlank { "Pinned Stop" }
                            }
                        if (displayName.isBlank()) null else name to displayName
                    }
                }.getOrNull()
            }

        private suspend fun throttleNominatim() {
            val elapsed = System.currentTimeMillis() - lastNominatimRequestMs
            if (elapsed < NOMINATIM_MIN_INTERVAL_MS) {
                delay(NOMINATIM_MIN_INTERVAL_MS - elapsed)
            }
            lastNominatimRequestMs = System.currentTimeMillis()
        }

        private suspend fun reverseWithDeviceGeocoder(point: GeoPoint): Pair<String, String>? {
            if (!Geocoder.isPresent()) return null
            val geocoder = Geocoder(context, Locale.getDefault())
            val address =
                runCatching {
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
                                },
                            )
                        }
                    } else {
                        @Suppress("DEPRECATION")
                        geocoder.getFromLocation(point.latitude, point.longitude, 1)?.firstOrNull()
                    }
                }.getOrNull() ?: return null

            val fullLine = address.getAddressLine(0).orEmpty()
            val shortName =
                listOfNotNull(
                    address.featureName?.takeIf { it != address.subThoroughfare && it.length > 2 },
                    address.thoroughfare,
                    address.subLocality,
                    address.locality,
                ).firstOrNull() ?: fullLine.substringBefore(",").ifBlank { "Pinned Stop" }

            val displayAddress =
                fullLine.ifBlank {
                    listOfNotNull(address.subLocality, address.locality, address.countryName)
                        .joinToString(", ")
                }
            return shortName to displayAddress
        }

        private suspend fun readCachedSearch(key: String): List<PlaceSearchResult>? {
            val entry = cacheDao.getByKey(key) ?: return null
            if (System.currentTimeMillis() - entry.cachedAtMs > CACHE_TTL_MS) return null
            return runCatching {
                val array = JSONArray(entry.payloadJson)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        add(
                            PlaceSearchResult(
                                id = obj.getString("id"),
                                name = obj.getString("name"),
                                address = obj.getString("address"),
                                latitude = obj.optDouble("lat").takeIf { !it.isNaN() },
                                longitude = obj.optDouble("lon").takeIf { !it.isNaN() },
                                source =
                                    runCatching {
                                        PlaceSource.valueOf(obj.getString("source"))
                                    }.getOrDefault(PlaceSource.OSM_NOMINATIM),
                            ),
                        )
                    }
                }
            }.getOrNull()
        }

        private suspend fun writeCachedSearch(
            key: String,
            results: List<PlaceSearchResult>,
        ) {
            val array = JSONArray()
            results.forEach { item ->
                val obj =
                    JSONObject().apply {
                        put("id", item.id)
                        put("name", item.name)
                        put("address", item.address)
                        item.latitude?.let { put("lat", it) }
                        item.longitude?.let { put("lon", it) }
                        put("source", item.source.name)
                    }
                array.put(obj)
            }
            cacheDao.upsert(
                CachedGeocodeEntity(
                    cacheKey = key,
                    payloadJson = array.toString(),
                    cachedAtMs = System.currentTimeMillis(),
                ),
            )
        }

        private suspend fun readCachedReverse(key: String): Pair<String, String>? {
            val entry = cacheDao.getByKey(key) ?: return null
            if (System.currentTimeMillis() - entry.cachedAtMs > CACHE_TTL_MS) return null
            return runCatching {
                val obj = JSONObject(entry.payloadJson)
                obj.getString("name") to obj.getString("address")
            }.getOrNull()
        }

        private suspend fun writeCachedReverse(
            key: String,
            name: String,
            address: String,
        ) {
            val obj =
                JSONObject().apply {
                    put("name", name)
                    put("address", address)
                }
            cacheDao.upsert(
                CachedGeocodeEntity(
                    cacheKey = key,
                    payloadJson = obj.toString(),
                    cachedAtMs = System.currentTimeMillis(),
                ),
            )
        }

        private fun dedupeKey(item: PlaceSearchResult): String =
            "${item.name.lowercase()}|${item.address.lowercase().take(24)}"

        companion object {
            private const val NOMINATIM_MIN_INTERVAL_MS = 1_100L
            private const val CACHE_TTL_MS = 30L * 24L * 60L * 60L * 1000L // 30 days
            private const val NOMINATIM_USER_AGENT =
                "NearByAlert-Android/1.0 (https://github.com/rahat4528/NearBy-Alert)"
        }
    }
