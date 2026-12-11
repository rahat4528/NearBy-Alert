package com.destinationalarm.app.ui.home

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
import androidx.compose.material.icons.filled.Map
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.destinationalarm.app.BuildConfig
import com.destinationalarm.app.domain.model.Destination
import com.destinationalarm.app.domain.model.DistanceUnit
import com.destinationalarm.app.domain.model.MapProviderPreference
import com.destinationalarm.app.domain.tracking.EtaCalculator
import com.destinationalarm.app.domain.tracking.TrackingState
import com.destinationalarm.app.domain.util.DistanceCalculator
import com.destinationalarm.app.ui.i18n.LocalAppStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenPicker: (destinationId: Long?) -> Unit,
    onOpenActiveTracking: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenOemHelp: () -> Unit,
    onOpenOnboarding: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val strings = LocalAppStrings.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = BuildConfig.APP_TITLE,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = strings.appSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenOemHelp) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = strings.oemHelpTitle
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = strings.settingsTitle
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                SetDestinationHeroButton(
                    title = strings.setDestination,
                    subtitle = strings.setDestinationSub,
                    onClick = { onOpenPicker(null) }
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AssistChip(
                        onClick = viewModel::triggerTestAlarm,
                        label = { Text(strings.testAlarm) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                    AssistChip(
                        onClick = onOpenOnboarding,
                        label = { Text(strings.onboardingTitle) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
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
                    onClear = { viewModel.clearActiveAlarm(context) }
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.favorites,
                        style = MaterialTheme.typography.titleMedium
                    )
                    val unitLabel = when (state.settings.distanceUnit) {
                        DistanceUnit.AUTO_METRIC -> "Units: Auto (m/km)"
                        DistanceUnit.METERS_ONLY -> "Units: Meters"
                        DistanceUnit.KILOMETERS_ONLY -> "Units: Kilometers"
                    }
                    AssistChip(
                        onClick = viewModel::cycleDistanceUnit,
                        label = { Text(unitLabel) }
                    )
                }
            }

            if (state.favorites.isEmpty()) {
                item {
                    EmptyHintCard(
                        title = strings.noFavorites,
                        subtitle = strings.noFavoritesSub
                    )
                }
            } else {
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(state.favorites, key = { it.id }) { fav ->
                            FavoriteCard(
                                destination = fav,
                                distanceUnit = state.settings.distanceUnit,
                                onEdit = { onOpenPicker(fav.id) },
                                onQuickArm = {
                                    viewModel.armSavedDestination(context, fav, onOpenActiveTracking)
                                },
                                onRemoveFavorite = { viewModel.removeFavorite(fav) }
                            )
                        }
                    }
                }
            }

            if (state.recents.isNotEmpty()) {
                item {
                    Text(
                        text = strings.recentStops,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(state.recents, key = { it.id }) { recent ->
                    RecentDestinationRow(
                        destination = recent,
                        distanceUnit = state.settings.distanceUnit,
                        onSelect = { onOpenPicker(recent.id) },
                        onQuickArm = {
                            viewModel.armSavedDestination(context, recent, onOpenActiveTracking)
                        },
                        onDelete = { viewModel.deleteDestination(recent) }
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
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp),
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        Icon(
            imageVector = Icons.Default.AddLocationAlt,
            contentDescription = null,
            modifier = Modifier.size(28.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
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
    onClear: () -> Unit
) {
    if (activeAlarm == null) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "No active destination alarm",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Pick a stop above to set your wake-up radius.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    } else {
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            ),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondary,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "ARMED • ${DistanceCalculator.formatRadiusLabel(activeAlarm.radiusMeters, distanceUnit)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(onClick = onClear) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear active alarm",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = activeAlarm.name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = activeAlarm.address,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                val liveSummary = tracking.remainingDistanceMeters?.let { dist ->
                    val distLabel = DistanceCalculator.formatDistance(dist, distanceUnit)
                    val etaLabel = EtaCalculator.formatEta(tracking.etaSeconds)
                    "Remaining: $distLabel • ETA $etaLabel"
                } ?: DistanceCalculator.formatCoordinates(
                    activeAlarm.latitude,
                    activeAlarm.longitude
                )
                Text(
                    text = liveSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onOpenTracking(activeAlarm) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (tracking.isTracking) "Live Map" else "Resume Trip")
                    }
                    OutlinedButton(
                        onClick = { onEdit(activeAlarm) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EditLocationAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit Stop")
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
    onRemoveFavorite: () -> Unit
) {
    val label = destination.favoriteLabel ?: destination.name
    val icon = when (label.lowercase()) {
        "home" -> Icons.Default.Home
        "office", "work" -> Icons.Default.Work
        "university", "campus", "school" -> Icons.Default.School
        else -> Icons.Default.Bookmark
    }

    ElevatedCard(
        onClick = onEdit,
        modifier = Modifier.width(220.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onRemoveFavorite,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Remove favorite",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = destination.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Radius: ${DistanceCalculator.formatRadiusLabel(destination.radiusMeters, distanceUnit)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            FilledTonalButton(
                onClick = onQuickArm,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Arm Alarm")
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
    onDelete: () -> Unit
) {
    Card(
        onClick = onSelect,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = destination.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${destination.address} • ${DistanceCalculator.formatRadiusLabel(destination.radiusMeters, distanceUnit)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onQuickArm) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Arm stop",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete stop",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmptyHintCard(title: String, subtitle: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        ),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
