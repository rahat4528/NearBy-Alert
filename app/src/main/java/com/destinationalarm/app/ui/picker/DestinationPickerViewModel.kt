package com.destinationalarm.app.ui.picker

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.destinationalarm.app.BuildConfig
import com.destinationalarm.app.domain.community.CommunityStop
import com.destinationalarm.app.domain.community.StopActionResult
import com.destinationalarm.app.domain.community.StopReportReason
import com.destinationalarm.app.domain.model.AppSettings
import com.destinationalarm.app.domain.model.Destination
import com.destinationalarm.app.domain.model.GeoPoint
import com.destinationalarm.app.domain.model.PlaceSearchResult
import com.destinationalarm.app.domain.model.PlaceSource
import com.destinationalarm.app.domain.repository.DestinationRepository
import com.destinationalarm.app.domain.repository.GeocodingProvider
import com.destinationalarm.app.domain.repository.LocationProvider
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.domain.repository.StopRepository
import com.destinationalarm.app.domain.util.DistanceCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt

data class PickerUiState(
    val pinnedLocation: GeoPoint? = null,
    val locationName: String = "",
    val locationAddress: String = "",
    val radiusMeters: Int = Destination.DEFAULT_RADIUS_METERS,
    val radiusInputText: String = Destination.DEFAULT_RADIUS_METERS.toString(),
    val searchQuery: String = "",
    val searchResults: List<PlaceSearchResult> = emptyList(),
    val isSearchDropdownVisible: Boolean = false,
    val isSearching: Boolean = false,
    val isResolvingPin: Boolean = false,
    val currentLocation: GeoPoint? = null,
    val cameraTarget: GeoPoint = GeoPoint.DHAKA_CENTER,
    val cameraMoveVersion: Int = 0,
    val isFavorite: Boolean = false,
    val favoriteLabel: String? = null,
    val showFavoriteDialog: Boolean = false,
    val editingDestinationId: Long? = null,
    val settings: AppSettings = AppSettings(),
    val hasGoogleMapsKey: Boolean = BuildConfig.ENABLE_GOOGLE_MAPS && BuildConfig.MAPS_API_KEY.isNotBlank(),
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val selectedCommunityStop: CommunityStop? = null,
    val showSuggestStopDialog: Boolean = false,
    val showReportStopDialog: Boolean = false,
    val isSubmittingCommunityAction: Boolean = false,
    val communityFeedbackMessage: String? = null,
)

@HiltViewModel
class DestinationPickerViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val destinationRepository: DestinationRepository,
        private val geocodingProvider: GeocodingProvider,
        private val locationProvider: LocationProvider,
        private val settingsRepository: SettingsRepository,
        private val stopRepository: StopRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(PickerUiState())
        val uiState: StateFlow<PickerUiState> = _uiState.asStateFlow()

        private var searchJob: Job? = null
        private var reverseGeocodeJob: Job? = null

        init {
            val destinationId = savedStateHandle.get<Long>("destinationId")?.takeIf { it > 0L }
            viewModelScope.launch {
                settingsRepository.settings.collect { appSettings ->
                    _uiState.update { it.copy(settings = appSettings) }
                }
            }
            viewModelScope.launch {
                val appSettings = settingsRepository.settings.first()
                val defaultRadius = appSettings.defaultRadiusMeters
                if (destinationId != null) {
                    loadExistingDestination(destinationId)
                } else {
                    _uiState.update {
                        it.copy(
                            radiusMeters = defaultRadius,
                            radiusInputText = defaultRadius.toString(),
                        )
                    }
                    refreshCurrentLocation(moveCameraIfUnpinned = true)
                }
                if (appSettings.communityStopsEnabled) {
                    val anchor = _uiState.value.currentLocation ?: GeoPoint.DHAKA_CENTER
                    runCatching {
                        stopRepository.syncNearbyStops(center = anchor, forceRefresh = false)
                    }
                }
            }
        }

        private suspend fun loadExistingDestination(id: Long) {
            val existing = destinationRepository.getDestinationById(id) ?: return
            val point = existing.geoPoint
            _uiState.update {
                it.copy(
                    editingDestinationId = existing.id,
                    pinnedLocation = point,
                    locationName = existing.name,
                    locationAddress = existing.address,
                    radiusMeters = DistanceCalculator.clampRadiusMeters(existing.radiusMeters),
                    radiusInputText = DistanceCalculator.clampRadiusMeters(existing.radiusMeters).toString(),
                    isFavorite = existing.isFavorite,
                    favoriteLabel = existing.favoriteLabel,
                    cameraTarget = point,
                    cameraMoveVersion = it.cameraMoveVersion + 1,
                )
            }
            refreshCurrentLocation(moveCameraIfUnpinned = false)
        }

        fun refreshCurrentLocation(moveCameraIfUnpinned: Boolean = true) {
            viewModelScope.launch {
                val current = locationProvider.getCurrentOrLastKnownLocation()
                if (current != null) {
                    _uiState.update { state ->
                        val shouldMove = moveCameraIfUnpinned && state.pinnedLocation == null
                        state.copy(
                            currentLocation = current,
                            cameraTarget = if (shouldMove) current else state.cameraTarget,
                            cameraMoveVersion =
                                if (shouldMove) state.cameraMoveVersion + 1 else state.cameraMoveVersion,
                        )
                    }
                }
            }
        }

        fun centerOnCurrentLocation() {
            viewModelScope.launch {
                val current = locationProvider.getCurrentOrLastKnownLocation()
                if (current != null) {
                    _uiState.update {
                        it.copy(
                            currentLocation = current,
                            cameraTarget = current,
                            cameraMoveVersion = it.cameraMoveVersion + 1,
                            errorMessage = null,
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(errorMessage = "Could not get GPS fix. Check location permission & GPS.")
                    }
                }
            }
        }

        fun onSearchQueryChanged(query: String) {
            _uiState.update {
                it.copy(
                    searchQuery = query,
                    isSearchDropdownVisible = true,
                    errorMessage = null,
                )
            }
            searchJob?.cancel()
            searchJob =
                viewModelScope.launch {
                    delay(300L)
                    _uiState.update { it.copy(isSearching = true) }
                    val bias = _uiState.value.currentLocation ?: _uiState.value.cameraTarget
                    val results = geocodingProvider.searchPlaces(query, bias)
                    _uiState.update {
                        it.copy(
                            searchResults = results,
                            isSearching = false,
                            isSearchDropdownVisible = true,
                        )
                    }
                }
        }

        fun onSearchFocused() {
            if (_uiState.value.searchResults.isEmpty()) {
                onSearchQueryChanged(_uiState.value.searchQuery)
            } else {
                _uiState.update { it.copy(isSearchDropdownVisible = true) }
            }
        }

        fun dismissSearchDropdown() {
            _uiState.update { it.copy(isSearchDropdownVisible = false) }
        }

        fun onSearchResultSelected(result: PlaceSearchResult) {
            viewModelScope.launch {
                _uiState.update {
                    it.copy(
                        isSearchDropdownVisible = false,
                        isResolvingPin = true,
                        searchQuery = result.name,
                        errorMessage = null,
                    )
                }
                val resolved = geocodingProvider.resolvePlaceCoordinates(result)
                val lat = resolved.latitude
                val lon = resolved.longitude
                if (lat == null || lon == null) {
                    _uiState.update {
                        it.copy(
                            isResolvingPin = false,
                            errorMessage = "Could not resolve coordinates for ${resolved.name}.",
                        )
                    }
                    return@launch
                }
                val point = GeoPoint(lat, lon)
                val communityStop =
                    if (resolved.source == PlaceSource.COMMUNITY_STOP) {
                        val stopId = resolved.communityStopId ?: resolved.id.removePrefix("community:")
                        stopRepository.getCachedStopById(stopId)
                    } else {
                        null
                    }
                _uiState.update {
                    it.copy(
                        pinnedLocation = point,
                        locationName = resolved.name,
                        locationAddress =
                            resolved.address.ifBlank {
                                DistanceCalculator.formatCoordinates(lat, lon)
                            },
                        cameraTarget = point,
                        cameraMoveVersion = it.cameraMoveVersion + 1,
                        isResolvingPin = false,
                        selectedCommunityStop = communityStop,
                    )
                }
            }
        }

        fun onMapTapped(point: GeoPoint) {
            val coords = DistanceCalculator.formatCoordinates(point.latitude, point.longitude)
            _uiState.update {
                it.copy(
                    pinnedLocation = point,
                    locationName = "Pinned Stop",
                    locationAddress = "Coordinates: $coords",
                    isSearchDropdownVisible = false,
                    isResolvingPin = true,
                    errorMessage = null,
                    selectedCommunityStop = null,
                )
            }
            reverseGeocodeJob?.cancel()
            reverseGeocodeJob =
                viewModelScope.launch {
                    val (name, address) = geocodingProvider.reverseGeocode(point)
                    _uiState.update {
                        it.copy(
                            locationName = name,
                            locationAddress = address,
                            isResolvingPin = false,
                        )
                    }
                }
        }

        fun onPresetRadiusSelected(meters: Int) {
            val clamped = DistanceCalculator.clampRadiusMeters(meters)
            _uiState.update {
                it.copy(
                    radiusMeters = clamped,
                    radiusInputText = clamped.toString(),
                )
            }
        }

        fun onRadiusSliderChanged(fraction: Float) {
            val meters = metersFromSliderFraction(fraction)
            _uiState.update {
                it.copy(
                    radiusMeters = meters,
                    radiusInputText = meters.toString(),
                )
            }
        }

        fun onRadiusTextChanged(input: String) {
            val digitsOnly = input.filter { it.isDigit() }
            val parsed = digitsOnly.toIntOrNull()
            _uiState.update { state ->
                state.copy(
                    radiusInputText = digitsOnly,
                    radiusMeters =
                        if (parsed != null) {
                            DistanceCalculator.clampRadiusMeters(parsed)
                        } else {
                            state.radiusMeters
                        },
                )
            }
        }

        fun normalizeRadiusInput() {
            _uiState.update { state ->
                val clamped =
                    DistanceCalculator.clampRadiusMeters(
                        state.radiusInputText.toIntOrNull() ?: state.radiusMeters,
                    )
                state.copy(
                    radiusMeters = clamped,
                    radiusInputText = clamped.toString(),
                )
            }
        }

        fun openFavoriteDialog() {
            _uiState.update { it.copy(showFavoriteDialog = true) }
        }

        fun closeFavoriteDialog() {
            _uiState.update { it.copy(showFavoriteDialog = false) }
        }

        fun setFavoriteLabel(label: String?) {
            val trimmed = label?.trim()?.takeIf { it.isNotEmpty() }
            _uiState.update {
                it.copy(
                    isFavorite = trimmed != null,
                    favoriteLabel = trimmed,
                    showFavoriteDialog = false,
                )
            }
        }

        fun clearFavorite() {
            _uiState.update {
                it.copy(
                    isFavorite = false,
                    favoriteLabel = null,
                    showFavoriteDialog = false,
                )
            }
        }

        fun confirmDestinationAlarm(onConfirmed: (Long) -> Unit) {
            val state = _uiState.value
            val pin = state.pinnedLocation
            if (pin == null) {
                _uiState.update { it.copy(errorMessage = "Tap the map or search to pick your stop first.") }
                return
            }

            viewModelScope.launch {
                _uiState.update { it.copy(isSaving = true) }
                val radius = DistanceCalculator.clampRadiusMeters(state.radiusMeters)
                val destination =
                    Destination(
                        id = state.editingDestinationId ?: 0L,
                        name = state.locationName.ifBlank { "Pinned Stop" },
                        address =
                            state.locationAddress.ifBlank {
                                DistanceCalculator.formatCoordinates(pin.latitude, pin.longitude)
                            },
                        latitude = pin.latitude,
                        longitude = pin.longitude,
                        radiusMeters = radius,
                        isFavorite = state.isFavorite,
                        favoriteLabel = state.favoriteLabel,
                    )
                val savedId = destinationRepository.setActiveAlarm(destination)
                settingsRepository.updateDefaultRadius(radius)
                _uiState.update { it.copy(isSaving = false) }
                onConfirmed(savedId)
            }
        }

        fun clearError() {
            _uiState.update { it.copy(errorMessage = null) }
        }

        fun clearCommunityFeedback() {
            _uiState.update { it.copy(communityFeedbackMessage = null) }
        }

        fun openSuggestStopDialog() {
            _uiState.update { it.copy(showSuggestStopDialog = true) }
        }

        fun dismissSuggestStopDialog() {
            _uiState.update { it.copy(showSuggestStopDialog = false) }
        }

        fun submitCommunityStopSuggestion(
            nameEn: String,
            nameBn: String,
        ) {
            val pin = _uiState.value.pinnedLocation ?: return
            val trimmedEn = nameEn.trim()
            val trimmedBn = nameBn.trim()
            if (trimmedEn.isBlank() && trimmedBn.isBlank()) {
                _uiState.update { it.copy(errorMessage = "Enter a stop name in English or Bangla.") }
                return
            }

            viewModelScope.launch {
                _uiState.update { it.copy(isSubmittingCommunityAction = true) }
                val res =
                    stopRepository.suggestStop(
                        nameBn = trimmedBn.ifBlank { trimmedEn },
                        nameEn = trimmedEn.ifBlank { trimmedBn },
                        location = pin,
                    )
                when (res) {
                    is StopActionResult.Success -> {
                        _uiState.update {
                            it.copy(
                                isSubmittingCommunityAction = false,
                                showSuggestStopDialog = false,
                                selectedCommunityStop = res.stop,
                                communityFeedbackMessage =
                                    "Stop submitted! Needs peer confirmations to go public.",
                            )
                        }
                    }
                    is StopActionResult.QueuedOffline -> {
                        _uiState.update {
                            it.copy(
                                isSubmittingCommunityAction = false,
                                showSuggestStopDialog = false,
                                selectedCommunityStop = res.localStop ?: it.selectedCommunityStop,
                                communityFeedbackMessage = res.reason,
                            )
                        }
                    }
                    is StopActionResult.RejectedDuplicate -> {
                        val existingName = res.check.conflictingStop?.nameEn ?: "nearby stop"
                        _uiState.update {
                            it.copy(
                                isSubmittingCommunityAction = false,
                                errorMessage = "Duplicate stop already exists nearby: $existingName",
                            )
                        }
                    }
                    is StopActionResult.Failed -> {
                        _uiState.update {
                            it.copy(
                                isSubmittingCommunityAction = false,
                                errorMessage = res.message,
                            )
                        }
                    }
                }
            }
        }

        fun confirmSelectedCommunityStop() {
            val stop = _uiState.value.selectedCommunityStop ?: return
            viewModelScope.launch {
                _uiState.update { it.copy(isSubmittingCommunityAction = true) }
                val res = stopRepository.confirmStop(stop.id, vote = 1)
                when (res) {
                    is StopActionResult.Success -> {
                        _uiState.update {
                            it.copy(
                                isSubmittingCommunityAction = false,
                                selectedCommunityStop = res.stop,
                                communityFeedbackMessage = "Thanks! Confirmation recorded.",
                            )
                        }
                    }
                    is StopActionResult.QueuedOffline -> {
                        _uiState.update {
                            it.copy(
                                isSubmittingCommunityAction = false,
                                selectedCommunityStop = res.localStop ?: it.selectedCommunityStop,
                                communityFeedbackMessage = res.reason,
                            )
                        }
                    }
                    is StopActionResult.RejectedDuplicate,
                    is StopActionResult.Failed,
                    -> {
                        _uiState.update {
                            it.copy(
                                isSubmittingCommunityAction = false,
                                errorMessage = (res as? StopActionResult.Failed)?.message ?: "Could not confirm stop.",
                            )
                        }
                    }
                }
            }
        }

        fun openReportStopDialog() {
            _uiState.update { it.copy(showReportStopDialog = true) }
        }

        fun dismissReportStopDialog() {
            _uiState.update { it.copy(showReportStopDialog = false) }
        }

        fun submitStopReport(reason: StopReportReason) {
            val stop = _uiState.value.selectedCommunityStop ?: return
            viewModelScope.launch {
                _uiState.update { it.copy(isSubmittingCommunityAction = true) }
                val res = stopRepository.reportStop(stop.id, reason)
                when (res) {
                    is StopActionResult.Success -> {
                        _uiState.update {
                            it.copy(
                                isSubmittingCommunityAction = false,
                                showReportStopDialog = false,
                                selectedCommunityStop = res.stop,
                                communityFeedbackMessage = "Report submitted for community review.",
                            )
                        }
                    }
                    is StopActionResult.QueuedOffline -> {
                        _uiState.update {
                            it.copy(
                                isSubmittingCommunityAction = false,
                                showReportStopDialog = false,
                                selectedCommunityStop = res.localStop ?: it.selectedCommunityStop,
                                communityFeedbackMessage = res.reason,
                            )
                        }
                    }
                    is StopActionResult.RejectedDuplicate,
                    is StopActionResult.Failed,
                    -> {
                        _uiState.update {
                            it.copy(
                                isSubmittingCommunityAction = false,
                                showReportStopDialog = false,
                                errorMessage = (res as? StopActionResult.Failed)?.message ?: "Could not report stop.",
                            )
                        }
                    }
                }
            }
        }

        companion object {
            private const val MIN_LOG = 10.0
            private const val MAX_LOG = 20_000.0

            /**
             * Maps 10m..20,000m onto 0f..1f logarithmically so small bus-stop radii
             * (10m, 100m, 300m, 500m) are just as easy to slide as multi-km highway radii.
             */
            fun sliderFractionFromMeters(meters: Int): Float {
                val clamped = DistanceCalculator.clampRadiusMeters(meters).toDouble()
                val ratio = (ln(clamped) - ln(MIN_LOG)) / (ln(MAX_LOG) - ln(MIN_LOG))
                return ratio.toFloat().coerceIn(0f, 1f)
            }

            fun metersFromSliderFraction(fraction: Float): Int {
                val f = fraction.coerceIn(0f, 1f).toDouble()
                val raw = exp(ln(MIN_LOG) + f * (ln(MAX_LOG) - ln(MIN_LOG)))
                val rounded =
                    when {
                        raw < 100 -> (raw / 5.0).roundToInt() * 5
                        raw < 1000 -> (raw / 25.0).roundToInt() * 25
                        else -> (raw / 100.0).roundToInt() * 100
                    }
                return DistanceCalculator.clampRadiusMeters(rounded)
            }
        }
    }
