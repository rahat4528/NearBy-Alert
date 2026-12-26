package com.destinationalarm.app.ui.home

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.destinationalarm.app.BuildConfig
import com.destinationalarm.app.R
import com.destinationalarm.app.domain.model.Destination
import com.destinationalarm.app.domain.model.DistanceUnit
import com.destinationalarm.app.domain.tracking.EtaCalculator
import com.destinationalarm.app.domain.tracking.TrackingState
import com.destinationalarm.app.domain.trip.StartTripResult
import com.destinationalarm.app.domain.util.DistanceCalculator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenPicker: (destinationId: Long?) -> Unit,
    onOpenActiveTracking: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenOemHelp: () -> Unit,
    onOpenOnboarding: () -> Unit,
    onOpenUserGuide: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val gpsOffMessage = stringResource(R.string.health_gps_disabled_message)
    val onStartBlocked: (StartTripResult) -> Unit = { result ->
        when (result) {
            StartTripResult.PermissionsMissing -> onOpenOnboarding()
            StartTripResult.GpsDisabled -> {
                Toast.makeText(context, gpsOffMessage, Toast.LENGTH_LONG).show()
                runCatching { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
            }
            else -> onOpenPicker(null)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = BuildConfig.APP_TITLE,
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = stringResource(R.string.app_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenOemHelp) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = stringResource(R.string.oem_help_title),
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = stringResource(R.string.settings_title),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                SetDestinationHeroButton(
                    title = stringResource(R.string.home_set_destination),
                    subtitle = stringResource(R.string.home_set_destination_sub),
                    onClick = { onOpenPicker(null) },
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AssistChip(
                        onClick = viewModel::triggerTestAlarm,
                        label = { Text(stringResource(R.string.home_test_alarm)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                    AssistChip(
                        onClick = onOpenOnboarding,
                        label = { Text(stringResource(R.string.onboarding_title)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }
            }

            item {
                ActiveAlarmSection(
                    activeAlarm = state.activeAlarm,
                    tracking = state.tracking,
                    distanceUnit = state.settings.distanceUnit,
                    onOpenTracking = { active ->
                        viewModel.startTrackingActiveAlarm(context, active)
                        onOpenActiveTracking()
                    },
                    onEdit = { active -> onOpenPicker(active.id) },
                    onClear = { viewModel.clearActiveAlarm(context) },
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.home_favorites),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    val unitLabel =
                        when (state.settings.distanceUnit) {
                            DistanceUnit.AUTO_METRIC -> stringResource(R.string.home_units_auto)
                            DistanceUnit.METERS_ONLY -> stringResource(R.string.home_units_meters)
                            DistanceUnit.KILOMETERS_ONLY -> stringResource(R.string.home_units_km)
                        }
                    AssistChip(
                        onClick = viewModel::cycleDistanceUnit,
                        label = { Text(unitLabel) },
                    )
                }
            }

            if (state.favorites.isEmpty()) {
                item {
                    EmptyHintCard(
                        title = stringResource(R.string.home_no_favorites),
                        subtitle = stringResource(R.string.home_no_favorites_sub),
                    )
                }
            } else {
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.favorites, key = { it.id }) { fav ->
                            FavoriteCard(
                                destination = fav,
                                distanceUnit = state.settings.distanceUnit,
                                onEdit = { onOpenPicker(fav.id) },
                                onQuickArm = {
                                    viewModel.armSavedDestination(context, fav, onOpenActiveTracking, onStartBlocked)
                                },
                                onRemoveFavorite = { viewModel.removeFavorite(fav) },
                            )
                        }
                    }
                }
            }

            if (state.recents.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.home_recent),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                items(state.recents, key = { it.id }) { recent ->
                    RecentDestinationRow(
                        destination = recent,
                        distanceUnit = state.settings.distanceUnit,
                        onSelect = { onOpenPicker(recent.id) },
                        onQuickArm = {
                            viewModel.armSavedDestination(context, recent, onOpenActiveTracking, onStartBlocked)
                        },
                        onDelete = { viewModel.deleteDestination(recent) },
                    )
                }
            }

            item {
                HowItWorksCard(
                    onOpenGuide = onOpenUserGuide,
                    onOpenSetup = onOpenOnboarding,
                )
            }

            item {
                Text(
                    text = stringResource(R.string.safety_disclaimer_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun HowItWorksCard(
    onOpenGuide: () -> Unit,
    onOpenSetup: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
            ),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.home_guide_card_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Text(
                text = stringResource(R.string.home_guide_step1),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                text = stringResource(R.string.home_guide_step2),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                text = stringResource(R.string.home_guide_step3),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = onOpenGuide,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = stringResource(R.string.home_chip_guide),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    onClick = onOpenSetup,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = stringResource(R.string.home_chip_setup),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun SetDestinationHeroButton(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier =
            Modifier
                .fillMaxWidth()
                .height(72.dp),
        shape = RoundedCornerShape(20.dp),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
    ) {
        Icon(
            imageVector = Icons.Default.AddLocationAlt,
            contentDescription = null,
            modifier = Modifier.size(28.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun ActiveAlarmSection(
    activeAlarm: Destination?,
    tracking: TrackingState,
    distanceUnit: DistanceUnit,
    onOpenTracking: (Destination) -> Unit,
    onEdit: (Destination) -> Unit,
    onClear: () -> Unit,
) {
    if (activeAlarm == null) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors =
                CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
            shape = RoundedCornerShape(16.dp),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = stringResource(R.string.home_no_active_alarm),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.home_no_active_alarm_sub),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    } else {
        val isServiceAlive = tracking.isTracking
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            colors =
                CardDefaults.elevatedCardColors(
                    containerColor =
                        if (isServiceAlive) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        },
                ),
            shape = RoundedCornerShape(20.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color =
                            if (isServiceAlive) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text =
                                if (isServiceAlive) {
                                    stringResource(
                                        R.string.home_live_tracking_badge,
                                        DistanceCalculator.formatRadiusLabel(activeAlarm.radiusMeters, distanceUnit),
                                    )
                                } else {
                                    stringResource(R.string.home_tracking_stopped_badge)
                                },
                            style = MaterialTheme.typography.labelLarge,
                            color =
                                if (isServiceAlive) {
                                    MaterialTheme.colorScheme.onSecondary
                                } else {
                                    MaterialTheme.colorScheme.onError
                                },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                    IconButton(onClick = onClear) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.home_clear_alarm_desc),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = activeAlarm.name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = activeAlarm.address,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                val liveSummary =
                    tracking.remainingDistanceMeters?.let { dist ->
                        val distLabel = DistanceCalculator.formatDistance(dist, distanceUnit)
                        val etaLabel = EtaCalculator.formatEta(tracking.etaSeconds)
                        stringResource(R.string.home_remaining_summary, distLabel, etaLabel)
                    } ?: DistanceCalculator.formatCoordinates(
                        activeAlarm.latitude,
                        activeAlarm.longitude,
                    )
                Text(
                    text = liveSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onOpenTracking(activeAlarm) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (tracking.isTracking) {
                                stringResource(R.string.home_live_map)
                            } else {
                                stringResource(R.string.home_resume_trip)
                            },
                        )
                    }
                    OutlinedButton(
                        onClick = { onEdit(activeAlarm) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Default.EditLocationAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.home_edit_stop))
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoriteCard(
    destination: Destination,
    distanceUnit: DistanceUnit,
    onEdit: () -> Unit,
    onQuickArm: () -> Unit,
    onRemoveFavorite: () -> Unit,
) {
    val label = destination.favoriteLabel ?: destination.name
    val icon =
        when (label.lowercase()) {
            "home" -> Icons.Default.Home
            "office", "work" -> Icons.Default.Work
            "university", "campus", "school" -> Icons.Default.School
            else -> Icons.Default.Bookmark
        }

    ElevatedCard(
        onClick = onEdit,
        modifier = Modifier.width(220.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onRemoveFavorite,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.action_remove),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = destination.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text =
                    stringResource(
                        R.string.home_radius_prefix,
                        DistanceCalculator.formatRadiusLabel(destination.radiusMeters, distanceUnit),
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))
            FilledTonalButton(
                onClick = onQuickArm,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.home_arm_alarm))
            }
        }
    }
}

@Composable
private fun RecentDestinationRow(
    destination: Destination,
    distanceUnit: DistanceUnit,
    onSelect: () -> Unit,
    onQuickArm: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        onClick = onSelect,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = destination.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${destination.address} • ${DistanceCalculator.formatRadiusLabel(
                        destination.radiusMeters,
                        distanceUnit,
                    )}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onQuickArm) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = stringResource(R.string.home_arm_alarm),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EmptyHintCard(
    title: String,
    subtitle: String,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            ),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
