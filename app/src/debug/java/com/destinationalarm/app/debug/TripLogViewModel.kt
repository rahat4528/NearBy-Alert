package com.destinationalarm.app.debug

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.destinationalarm.app.domain.recorder.RecordedTrip
import com.destinationalarm.app.domain.recorder.RecordedTripEntry
import com.destinationalarm.app.domain.recorder.TripRecorder
import com.destinationalarm.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TripLogUiState(
    val recorderEnabled: Boolean = false,
    val trips: List<RecordedTrip> = emptyList(),
    val selectedTrip: RecordedTrip? = null,
    val selectedEntries: List<RecordedTripEntry> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TripLogViewModel
    @Inject
    constructor(
        private val tripRecorder: TripRecorder,
        private val settingsRepository: SettingsRepository,
        private val shareExporter: TripShareExporter,
    ) : ViewModel() {
        private val selectedTripId = MutableStateFlow<Long?>(null)

        private val selectedEntriesFlow =
            selectedTripId.flatMapLatest { id ->
                if (id == null) flowOf(emptyList()) else tripRecorder.observeEntries(id)
            }

        val uiState: StateFlow<TripLogUiState> =
            combine(
                settingsRepository.settings,
                tripRecorder.observeTrips(),
                selectedTripId,
                selectedEntriesFlow,
            ) { settings, trips, selId, entries ->
                val selected = trips.firstOrNull { it.id == selId }
                TripLogUiState(
                    recorderEnabled = settings.tripRecorderEnabled,
                    trips = trips,
                    selectedTrip = selected,
                    selectedEntries = entries,
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = TripLogUiState(),
            )

        fun setRecorderEnabled(enabled: Boolean) {
            viewModelScope.launch {
                settingsRepository.updateTripRecorderEnabled(enabled)
            }
        }

        fun selectTrip(tripId: Long?) {
            selectedTripId.value = tripId
        }

        fun exportTrip(
            context: Context,
            tripId: Long,
            format: TripExportFormat,
        ) {
            viewModelScope.launch {
                val pair = tripRecorder.getTripWithEntries(tripId) ?: return@launch
                shareExporter.shareTrip(context, pair.first, pair.second, format)
            }
        }

        fun deleteTrip(tripId: Long) {
            viewModelScope.launch {
                if (selectedTripId.value == tripId) {
                    selectedTripId.value = null
                }
                tripRecorder.deleteTrip(tripId)
            }
        }
    }
