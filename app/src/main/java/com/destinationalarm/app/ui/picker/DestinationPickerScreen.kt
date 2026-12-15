package com.destinationalarm.app.ui.picker

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.destinationalarm.app.BuildConfig
import com.destinationalarm.app.R
import com.destinationalarm.app.domain.community.CommunityStopStatus
import com.destinationalarm.app.domain.community.StopReportReason
import com.destinationalarm.app.domain.model.PlaceSearchResult
import com.destinationalarm.app.domain.model.PlaceSource
import com.destinationalarm.app.domain.tracking.BackupGeofencePolicy
import com.destinationalarm.app.domain.util.DistanceCalculator
import com.destinationalarm.app.ui.map.MapProviderResolver
import com.destinationalarm.app.ui.map.MapViewportState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DestinationPickerScreen(
    viewModel: DestinationPickerViewModel,
    onNavigateBack: () -> Unit,
    onAlarmConfirmed: (Long) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }

    var hasLocationPermission by remember {
        mutableStateOf(hasAnyLocationPermission(context))
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions(),
        ) { grants ->
            val granted =
                grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                    grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            hasLocationPermission = granted
            if (granted) {
                viewModel.centerOnCurrentLocation()
            }
        }

    LaunchedEffect(Unit) {
        if (!hasLocationPermission) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearError()
        }
    }

    LaunchedEffect(state.communityFeedbackMessage) {
        state.communityFeedbackMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearCommunityFeedback()
        }
    }

    val mapProvider =
        MapProviderResolver.resolve(
            preference = state.settings.mapProvider,
            hasGoogleMapsKey = state.hasGoogleMapsKey,
            buildFlagEnabled = BuildConfig.ENABLE_GOOGLE_MAPS,
        )

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
        ) {
            // Map + floating search bar & my-location FAB
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f),
            ) {
                mapProvider.RenderMap(
                    modifier = Modifier.fillMaxSize(),
                    state =
                        MapViewportState(
                            cameraTarget = state.cameraTarget,
                            cameraMoveVersion = state.cameraMoveVersion,
                            pinnedLocation = state.pinnedLocation,
                            pinnedTitle = state.locationName,
                            radiusMeters = state.radiusMeters,
                            userLocation = state.currentLocation,
                            hasLocationPermission = hasLocationPermission,
                        ),
                    onMapClick = { point ->
                        focusManager.clearFocus()
                        viewModel.onMapTapped(point)
                    },
                )

                // Top floating Search Card + Dropdown
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        tonalElevation = 6.dp,
                        shadowElevation = 6.dp,
                    ) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = onNavigateBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.action_back),
                                )
                            }
                            OutlinedTextField(
                                value = state.searchQuery,
                                onValueChange = viewModel::onSearchQueryChanged,
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .onFocusChanged { if (it.isFocused) viewModel.onSearchFocused() },
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.picker_search_hint),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(Icons.Default.Search, contentDescription = null)
                                },
                                trailingIcon = {
                                    if (state.isSearching) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                        )
                                    } else if (state.searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { viewModel.onSearchQueryChanged("") }) {
                                            Icon(
                                                Icons.Default.Clear,
                                                contentDescription = stringResource(R.string.action_clear),
                                            )
                                        }
                                    }
                                },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                            )
                        }
                    }

                    if (state.isSearchDropdownVisible && state.searchResults.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Card(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 240.dp),
                            shape = RoundedCornerShape(14.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                        ) {
                            LazyColumn {
                                items(state.searchResults, key = { it.id }) { item ->
                                    SearchResultItem(
                                        item = item,
                                        onClick = {
                                            focusManager.clearFocus()
                                            viewModel.onSearchResultSelected(item)
                                        },
                                    )
                                    HorizontalDivider()
                                }
                            }
                        }
                    }
                }

                // Helper pill when no pin is dropped yet
                if (state.pinnedLocation == null && !state.isSearchDropdownVisible) {
                    Surface(
                        modifier =
                            Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 12.dp),
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.88f),
                    ) {
                        Text(
                            text = stringResource(R.string.picker_tap_hint),
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }

                // My Location FAB
                FloatingActionButton(
                    onClick = {
                        if (hasLocationPermission) {
                            viewModel.centerOnCurrentLocation()
                        } else {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                ),
                            )
                        }
                    },
                    modifier =
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = stringResource(R.string.picker_center_location),
                    )
                }
            }

            // Bottom Destination Info + Radius Picker Sheet
            Surface(
                tonalElevation = 8.dp,
                shadowElevation = 10.dp,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Selected Location Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text =
                                    if (state.pinnedLocation != null) {
                                        state.locationName
                                    } else {
                                        stringResource(R.string.picker_no_stop_selected)
                                    },
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text =
                                    if (state.pinnedLocation != null) {
                                        val coords =
                                            DistanceCalculator.formatCoordinates(
                                                state.pinnedLocation!!.latitude,
                                                state.pinnedLocation!!.longitude,
                                            )
                                        "${state.locationAddress} • $coords"
                                    } else {
                                        stringResource(R.string.picker_no_stop_hint)
                                    },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (state.pinnedLocation != null &&
                            state.settings.communityStopsEnabled &&
                            state.selectedCommunityStop == null
                        ) {
                            IconButton(onClick = viewModel::openSuggestStopDialog) {
                                Icon(
                                    imageVector = Icons.Default.AddLocationAlt,
                                    contentDescription = stringResource(R.string.picker_suggest_stop),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        if (state.pinnedLocation != null) {
                            IconButton(onClick = viewModel::openFavoriteDialog) {
                                Icon(
                                    imageVector =
                                        if (state.isFavorite) {
                                            Icons.Default.Bookmark
                                        } else {
                                            Icons.Default.BookmarkBorder
                                        },
                                    contentDescription = stringResource(R.string.picker_save_favorite_title),
                                    tint =
                                        if (state.isFavorite) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                )
                            }
                        }
                    }

                    state.selectedCommunityStop?.takeIf { state.settings.communityStopsEnabled }?.let { stop ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text =
                                    if (stop.status == CommunityStopStatus.APPROVED) {
                                        stringResource(
                                            R.string.picker_stop_confirmations_approved,
                                            stop.confirmCount,
                                        )
                                    } else {
                                        stringResource(
                                            R.string.picker_stop_confirmations_pending,
                                            stop.confirmCount,
                                        )
                                    },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            TextButton(
                                onClick = viewModel::confirmSelectedCommunityStop,
                                enabled = !state.isSubmittingCommunityAction && stop.userVote != 1,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ThumbUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text =
                                        if (stop.userVote == 1) {
                                            stringResource(R.string.picker_confirmed_stop)
                                        } else {
                                            stringResource(R.string.picker_confirm_stop, stop.confirmCount)
                                        },
                                )
                            }
                            TextButton(
                                onClick = viewModel::openReportStopDialog,
                                enabled = !state.isSubmittingCommunityAction && !stop.reportedByMe,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Flag,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text =
                                        if (stop.reportedByMe) {
                                            stringResource(R.string.picker_reported_stop)
                                        } else {
                                            stringResource(R.string.picker_report_stop)
                                        },
                                )
                            }
                        }
                    }

                    // Preset Distance Chips (1 km, 500 m, 300 m, 100 m, 10 m)
                    Text(
                        text =
                            stringResource(
                                R.string.picker_wakeup_radius,
                                DistanceCalculator.formatRadiusLabel(
                                    state.radiusMeters,
                                    state.settings.distanceUnit,
                                ),
                            ),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DistanceCalculator.RADIUS_PRESETS_METERS.forEach { preset ->
                            FilterChip(
                                selected = state.radiusMeters == preset,
                                onClick = { viewModel.onPresetRadiusSelected(preset) },
                                label = {
                                    Text(
                                        DistanceCalculator.formatRadiusLabel(
                                            preset,
                                            state.settings.distanceUnit,
                                        ),
                                    )
                                },
                            )
                        }
                    }

                    // Custom Distance Slider + Exact Meters Input (10 m to 20 km)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Slider(
                            value = DestinationPickerViewModel.sliderFractionFromMeters(state.radiusMeters),
                            onValueChange = viewModel::onRadiusSliderChanged,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = state.radiusInputText,
                            onValueChange = viewModel::onRadiusTextChanged,
                            modifier = Modifier.width(116.dp),
                            singleLine = true,
                            label = { Text(stringResource(R.string.picker_meters_label)) },
                            suffix = { Text(stringResource(R.string.picker_meters_suffix)) },
                            keyboardOptions =
                                KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done,
                                ),
                            keyboardActions =
                                KeyboardActions(
                                    onDone = {
                                        viewModel.normalizeRadiusInput()
                                        focusManager.clearFocus()
                                    },
                                ),
                        )
                    }

                    if (BackupGeofencePolicy.isSmallRadius(state.radiusMeters)) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors =
                                CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(R.string.picker_small_radius_notice),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                    }

                    // Primary CTA
                    Button(
                        onClick = {
                            viewModel.normalizeRadiusInput()
                            viewModel.confirmDestinationAlarm(onAlarmConfirmed)
                        },
                        enabled = state.pinnedLocation != null && !state.isSaving,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text =
                                if (state.isSaving) {
                                    stringResource(R.string.picker_saving)
                                } else {
                                    stringResource(R.string.picker_confirm_alarm)
                                },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }

    if (state.showFavoriteDialog) {
        FavoriteLabelDialog(
            initialLabel = state.favoriteLabel ?: "",
            isCurrentlyFavorite = state.isFavorite,
            onDismiss = viewModel::closeFavoriteDialog,
            onSave = viewModel::setFavoriteLabel,
            onRemove = viewModel::clearFavorite,
        )
    }

    if (state.showSuggestStopDialog) {
        SuggestStopDialog(
            initialName = state.locationName.takeUnless { it == "Pinned Stop" }.orEmpty(),
            isSubmitting = state.isSubmittingCommunityAction,
            onDismiss = viewModel::dismissSuggestStopDialog,
            onSubmit = viewModel::submitCommunityStopSuggestion,
        )
    }

    if (state.showReportStopDialog) {
        ReportStopDialog(
            onDismiss = viewModel::dismissReportStopDialog,
            onReportReason = viewModel::submitStopReport,
        )
    }
}

@Composable
private fun SearchResultItem(
    item: PlaceSearchResult,
    onClick: () -> Unit,
) {
    val badge =
        when (item.source) {
            PlaceSource.COMMUNITY_STOP -> stringResource(R.string.badge_community_stop)
            PlaceSource.GOOGLE_PLACES -> stringResource(R.string.badge_google)
            PlaceSource.OSM_NOMINATIM -> stringResource(R.string.badge_osm)
            PlaceSource.OFFLINE_DHAKA_PRESET -> stringResource(R.string.badge_dhaka_stop)
            PlaceSource.DEVICE_GEOCODER -> stringResource(R.string.badge_device)
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.LocationOn,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.address,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(8.dp),
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun FavoriteLabelDialog(
    initialLabel: String,
    isCurrentlyFavorite: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onRemove: () -> Unit,
) {
    var customLabel by remember { mutableStateOf(initialLabel) }
    val presets =
        listOf(
            stringResource(R.string.picker_fav_home),
            stringResource(R.string.picker_fav_office),
            stringResource(R.string.picker_fav_university),
        )
    val defaultFavName = stringResource(R.string.picker_fav_default)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.picker_save_favorite_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.picker_save_favorite_prompt),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.forEach { preset ->
                        FilterChip(
                            selected = customLabel.equals(preset, ignoreCase = true),
                            onClick = { customLabel = preset },
                            label = { Text(preset) },
                        )
                    }
                }
                OutlinedTextField(
                    value = customLabel,
                    onValueChange = { customLabel = it },
                    label = { Text(stringResource(R.string.picker_label_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(customLabel.ifBlank { defaultFavName }) },
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            Row {
                if (isCurrentlyFavorite) {
                    OutlinedButton(onClick = onRemove) {
                        Text(stringResource(R.string.action_remove))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        },
    )
}

@Composable
private fun SuggestStopDialog(
    initialName: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (nameEn: String, nameBn: String) -> Unit,
) {
    var nameEn by remember { mutableStateOf(initialName) }
    var nameBn by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.picker_suggest_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.picker_suggest_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = nameEn,
                    onValueChange = { nameEn = it },
                    label = { Text(stringResource(R.string.picker_suggest_name_en)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = nameBn,
                    onValueChange = { nameBn = it },
                    label = { Text(stringResource(R.string.picker_suggest_name_bn)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(nameEn, nameBn) },
                enabled = !isSubmitting && (nameEn.isNotBlank() || nameBn.isNotBlank()),
            ) {
                Text(stringResource(R.string.picker_suggest_submit))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun ReportStopDialog(
    onDismiss: () -> Unit,
    onReportReason: (StopReportReason) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.picker_report_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StopReportReason.entries.forEach { reason ->
                    val label =
                        when (reason) {
                            StopReportReason.DUPLICATE -> stringResource(R.string.report_reason_duplicate)
                            StopReportReason.WRONG_LOCATION -> stringResource(R.string.report_reason_wrong_location)
                            StopReportReason.WRONG_NAME -> stringResource(R.string.report_reason_wrong_name)
                            StopReportReason.DOES_NOT_EXIST -> stringResource(R.string.report_reason_does_not_exist)
                            StopReportReason.SPAM -> stringResource(R.string.report_reason_spam)
                        }
                    OutlinedButton(
                        onClick = { onReportReason(reason) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(label)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

private fun hasAnyLocationPermission(context: android.content.Context): Boolean {
    val fine =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
    val coarse =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
}
