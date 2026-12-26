package com.destinationalarm.app.ui.tracking

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.destinationalarm.app.BuildConfig
import com.destinationalarm.app.R
import com.destinationalarm.app.domain.health.HealthIssueType
import com.destinationalarm.app.domain.health.HealthSeverity
import com.destinationalarm.app.domain.health.HealthWarning
import com.destinationalarm.app.domain.model.GeoPoint
import com.destinationalarm.app.domain.tracking.DetectedActivityType
import com.destinationalarm.app.domain.tracking.DutyCycleMode
import com.destinationalarm.app.domain.tracking.EtaCalculator
import com.destinationalarm.app.domain.tracking.TrackingStatus
import com.destinationalarm.app.domain.util.DistanceCalculator
import com.destinationalarm.app.ui.health.messageRes
import com.destinationalarm.app.ui.health.titleRes
import com.destinationalarm.app.ui.map.MapProviderResolver
import com.destinationalarm.app.ui.map.MapViewportState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveTrackingScreen(
    viewModel: ActiveTrackingViewModel,
    onNavigateBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val tracking = state.tracking
    val destination = tracking.destination

    var cameraVersion by remember { mutableIntStateOf(1) }

    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) { _ -> }

    LaunchedEffect(Unit) {
        viewModel.ensureTrackingStarted(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted =
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(tracking.currentLocation == null) {
        if (tracking.currentLocation != null) {
            cameraVersion += 1
        }
    }

    val mapProvider =
        MapProviderResolver.resolve(
            preference = state.settings.mapProvider,
            hasGoogleMapsKey = state.hasGoogleMapsKey,
            buildFlagEnabled = BuildConfig.ENABLE_GOOGLE_MAPS,
        )

    val hasLocationPermission =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = destination?.name ?: stringResource(R.string.tracking_default_title),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.tracking_map_label, mapProvider.displayName),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f),
            ) {
                val cameraTarget =
                    tracking.currentLocation
                        ?: destination?.geoPoint
                        ?: GeoPoint.DHAKA_CENTER

                mapProvider.RenderMap(
                    modifier = Modifier.fillMaxSize(),
                    state =
                        MapViewportState(
                            cameraTarget = cameraTarget,
                            cameraMoveVersion = cameraVersion,
                            pinnedLocation = destination?.geoPoint,
                            pinnedTitle = destination?.name.orEmpty(),
                            radiusMeters = destination?.radiusMeters ?: 500,
                            userLocation = tracking.currentLocation,
                            showUserDestinationLine = true,
                            hasLocationPermission = hasLocationPermission,
                        ),
                    onMapClick = null,
                )

                val intervalLabel =
                    if (tracking.policyIntervalMs < 1_000L) {
                        "${tracking.policyIntervalMs}ms"
                    } else if (tracking.policyIntervalMs % 1_000L == 0L) {
                        "${tracking.policyIntervalMs / 1_000L}s"
                    } else {
                        String.format(java.util.Locale.US, "%.1fs", tracking.policyIntervalMs / 1000.0)
                    }
                val modeBadge =
                    when (tracking.policyMode) {
                        DutyCycleMode.INITIAL_ACQUISITION ->
                            stringResource(R.string.tracking_status_policy_initial, intervalLabel)
                        DutyCycleMode.HIGH_PRECISION_APPROACH ->
                            stringResource(R.string.tracking_status_policy_high, intervalLabel)
                        DutyCycleMode.STALE_RECOVERY ->
                            stringResource(R.string.tracking_status_policy_recovery, intervalLabel)
                        DutyCycleMode.BALANCED_MOVING ->
                            stringResource(R.string.tracking_status_policy_balanced, intervalLabel)
                        DutyCycleMode.RELAXED_FAR_STILL ->
                            stringResource(R.string.tracking_status_policy_still, intervalLabel)
                    }
                val activityLabel =
                    when (tracking.detectedActivity) {
                        DetectedActivityType.IN_VEHICLE ->
                            stringResource(R.string.tracking_activity_in_vehicle)
                        DetectedActivityType.STILL ->
                            stringResource(R.string.tracking_activity_still)
                        DetectedActivityType.WALKING ->
                            stringResource(R.string.tracking_activity_walking)
                        DetectedActivityType.ON_BICYCLE ->
                            stringResource(R.string.tracking_activity_bicycle)
                        DetectedActivityType.UNKNOWN -> null
                    }
                val trackingLabel =
                    if (activityLabel != null) {
                        stringResource(R.string.tracking_status_with_activity, modeBadge, activityLabel)
                    } else {
                        modeBadge
                    }
                val statusBadge =
                    when (tracking.status) {
                        TrackingStatus.APPROACHING -> stringResource(R.string.tracking_status_approaching)
                        TrackingStatus.ALARM_TRIGGERED -> stringResource(R.string.tracking_status_triggered)
                        TrackingStatus.SIGNAL_WEAK -> stringResource(R.string.tracking_status_weak)
                        TrackingStatus.TRACKING -> trackingLabel
                        TrackingStatus.IDLE -> stringResource(R.string.tracking_status_starting)
                    }

                val badgeColor =
                    when (tracking.status) {
                        TrackingStatus.ALARM_TRIGGERED -> MaterialTheme.colorScheme.error
                        TrackingStatus.APPROACHING -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.primary
                    }
                val badgeTextColor =
                    when (tracking.status) {
                        TrackingStatus.ALARM_TRIGGERED -> MaterialTheme.colorScheme.onError
                        TrackingStatus.APPROACHING -> MaterialTheme.colorScheme.onSecondary
                        else -> MaterialTheme.colorScheme.onPrimary
                    }

                Surface(
                    modifier =
                        Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp),
                    shape = RoundedCornerShape(50),
                    color = badgeColor,
                    shadowElevation = 6.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = badgeTextColor,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = statusBadge,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = badgeTextColor,
                        )
                    }
                }

                if (state.healthWarnings.isNotEmpty()) {
                    val primaryWarning = state.healthWarnings.first()
                    HealthWarningBanner(
                        warning = primaryWarning,
                        modifier =
                            Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        onFixClick = {
                            when (primaryWarning.type) {
                                HealthIssueType.GPS_DISABLED -> {
                                    context.startActivity(
                                        Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS),
                                    )
                                }
                                HealthIssueType.LOCATION_PERMISSION_MISSING,
                                HealthIssueType.BACKGROUND_LOCATION_MISSING,
                                -> {
                                    context.startActivity(
                                        Intent(
                                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.fromParts("package", context.packageName, null),
                                        ),
                                    )
                                }
                                HealthIssueType.FULL_SCREEN_INTENT_MISSING -> {
                                    val intent =
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                                            Intent(
                                                Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                                                Uri.fromParts("package", context.packageName, null),
                                            )
                                        } else {
                                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                            }
                                        }
                                    runCatching { context.startActivity(intent) }
                                }
                                HealthIssueType.ALARM_MUTED_BY_DND -> {
                                    // The Do Not Disturb page has no public constant and some phones lack it.
                                    runCatching {
                                        context.startActivity(Intent("android.settings.ZEN_MODE_SETTINGS"))
                                    }.recoverCatching {
                                        context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS))
                                    }
                                }
                                HealthIssueType.LOW_BATTERY,
                                HealthIssueType.NO_GPS_FIX_TOO_LONG,
                                -> {
                                    viewModel.refreshHealthWarnings()
                                }
                            }
                        },
                    )
                }
            }

            Surface(
                tonalElevation = 8.dp,
                shadowElevation = 12.dp,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.tracking_distance_left),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text =
                                    tracking.remainingDistanceMeters?.let {
                                        DistanceCalculator.formatDistance(it, state.settings.distanceUnit)
                                    } ?: stringResource(R.string.tracking_waiting_gps),
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.tracking_eta_label),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = EtaCalculator.formatEta(tracking.etaSeconds),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MetricPill(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Default.Speed,
                            label = stringResource(R.string.tracking_bus_speed),
                            value =
                                tracking.speedMps?.let {
                                    stringResource(R.string.tracking_speed_kmh, (it * 3.6f).roundToInt())
                                } ?: stringResource(R.string.tracking_speed_unknown),
                        )
                        MetricPill(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Default.GpsFixed,
                            label = stringResource(R.string.tracking_gps_accuracy),
                            value =
                                tracking.accuracyMeters?.let {
                                    stringResource(R.string.tracking_accuracy_m, it.roundToInt())
                                } ?: stringResource(R.string.tracking_accuracy_unknown),
                        )
                    }

                    ElevatedButton(
                        onClick = {
                            viewModel.cancelTrip(context, onNavigateBack)
                        },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors =
                            ButtonDefaults.elevatedButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.tracking_cancel),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Text(
                        text = stringResource(R.string.safety_disclaimer_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun HealthWarningBanner(
    warning: HealthWarning,
    modifier: Modifier = Modifier,
    onFixClick: () -> Unit,
) {
    val isCritical = warning.severity == HealthSeverity.CRITICAL
    Card(
        modifier = modifier.fillMaxWidth(),
        colors =
            CardDefaults.cardColors(
                containerColor =
                    if (isCritical) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
            ),
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.WarningAmber,
                contentDescription = null,
                tint =
                    if (isCritical) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(warning.type.titleRes),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(warning.type.messageRes),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (warning.type == HealthIssueType.GPS_DISABLED ||
                warning.type == HealthIssueType.LOCATION_PERMISSION_MISSING ||
                warning.type == HealthIssueType.BACKGROUND_LOCATION_MISSING ||
                warning.type == HealthIssueType.FULL_SCREEN_INTENT_MISSING ||
                warning.type == HealthIssueType.ALARM_MUTED_BY_DND
            ) {
                TextButton(onClick = onFixClick) {
                    Text(stringResource(R.string.action_fix))
                }
            }
        }
    }
}

@Composable
private fun MetricPill(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
