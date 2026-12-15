package com.destinationalarm.app.debug

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.destinationalarm.app.R
import com.destinationalarm.app.domain.recorder.RecordedTrip
import com.destinationalarm.app.domain.recorder.RecordedTripEntry
import com.destinationalarm.app.domain.recorder.TripEntryType
import com.destinationalarm.app.domain.recorder.TripLogScreenProvider
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DebugTripLogScreenProvider
    @Inject
    constructor() : TripLogScreenProvider {
        override val isAvailable: Boolean = true

        @Composable
        override fun Content(onNavigateBack: () -> Unit) {
            val viewModel: TripLogViewModel = hiltViewModel()
            TripLogScreen(viewModel = viewModel, onNavigateBack = onNavigateBack)
        }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripLogScreen(
    viewModel: TripLogViewModel,
    onNavigateBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(state.selectedTrip?.destinationName ?: stringResource(R.string.trip_log_title))
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (state.selectedTrip != null) {
                                viewModel.selectTrip(null)
                            } else {
                                onNavigateBack()
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        val selected = state.selectedTrip
        if (selected != null) {
            TripEntriesDetailList(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                trip = selected,
                entries = state.selectedEntries,
                onExportCsv = { viewModel.exportTrip(context, selected.id, TripExportFormat.CSV) },
                onExportGpx = { viewModel.exportTrip(context, selected.id, TripExportFormat.GPX) },
            )
        } else {
            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Card(shape = RoundedCornerShape(16.dp)) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.trip_log_recorder_toggle),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = stringResource(R.string.trip_log_recorder_sub),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = state.recorderEnabled,
                                onCheckedChange = viewModel::setRecorderEnabled,
                            )
                        }
                    }
                }

                if (state.trips.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors =
                                CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                ),
                        ) {
                            Text(
                                text = stringResource(R.string.trip_log_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                } else {
                    items(state.trips, key = { it.id }) { trip ->
                        RecordedTripCard(
                            trip = trip,
                            onClick = { viewModel.selectTrip(trip.id) },
                            onExportCsv = { viewModel.exportTrip(context, trip.id, TripExportFormat.CSV) },
                            onExportGpx = { viewModel.exportTrip(context, trip.id, TripExportFormat.GPX) },
                            onDelete = { viewModel.deleteTrip(trip.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordedTripCard(
    trip: RecordedTrip,
    onClick: () -> Unit,
    onExportCsv: () -> Unit,
    onExportGpx: () -> Unit,
    onDelete: () -> Unit,
) {
    val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = trip.destinationName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = dateFormat.format(Date(trip.startedAtMs)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    color =
                        if (trip.alarmFiredAtMs != null) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text =
                            if (trip.alarmFiredAtMs != null) {
                                stringResource(R.string.trip_log_alarm_fired)
                            } else {
                                stringResource(R.string.trip_log_no_alarm)
                            },
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = stringResource(R.string.action_delete),
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text =
                    stringResource(
                        R.string.trip_log_fixes_events,
                        trip.fixCount,
                        trip.eventCount,
                        trip.radiusMeters,
                    ),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onExportCsv, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.trip_log_export_csv))
                }
                OutlinedButton(onClick = onExportGpx, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.trip_log_export_gpx))
                }
            }
        }
    }
}

@Composable
private fun TripEntriesDetailList(
    modifier: Modifier,
    trip: RecordedTrip,
    entries: List<RecordedTripEntry>,
    onExportCsv: () -> Unit,
    onExportGpx: () -> Unit,
) {
    val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = onExportCsv, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.trip_log_export_csv))
                }
                OutlinedButton(onClick = onExportGpx, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.trip_log_export_gpx))
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text =
                    stringResource(
                        R.string.trip_log_fixes_events,
                        trip.fixCount,
                        trip.eventCount,
                        trip.radiusMeters,
                    ),
                style = MaterialTheme.typography.labelLarge,
            )
        }

        items(entries.reversed(), key = { it.id }) { entry ->
            val isEvent = entry.entryType == TripEntryType.EVENT
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors =
                    CardDefaults.cardColors(
                        containerColor =
                            if (isEvent) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                    ),
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    val header =
                        if (isEvent) {
                            "${timeFormat.format(Date(entry.timestampMs))} • ${entry.eventType.name}"
                        } else {
                            "${timeFormat.format(Date(entry.timestampMs))} • FIX"
                        }
                    Text(
                        text = header,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    val distStr =
                        entry.distanceToDestMeters?.let {
                            String.format(Locale.US, "%.0fm", it)
                        } ?: "--"
                    val accStr =
                        entry.accuracyMeters?.let {
                            String.format(Locale.US, "%.0fm", it)
                        } ?: "--"
                    val summaryLine =
                        "dist=$distStr acc=$accStr bat=${entry.batteryPercent}% " +
                            "${entry.serviceState} ${entry.note}"
                    Text(
                        text = summaryLine.trim(),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}
