package com.destinationalarm.app.ui.onboarding

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.destinationalarm.app.BuildConfig
import com.destinationalarm.app.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    canNavigateBack: Boolean,
    onNavigateBack: () -> Unit,
    onOpenOemHelp: () -> Unit,
    onCompleted: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val status = state.permissionStatus
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showBackgroundDisclosureDialog by remember { mutableStateOf(false) }
    var showActivityDisclosureDialog by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    viewModel.refreshStatus()
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val fineLocationLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions(),
        ) { viewModel.refreshStatus() }

    val backgroundLocationLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { viewModel.refreshStatus() }

    val notificationLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { viewModel.refreshStatus() }

    val activityRecognitionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { viewModel.refreshStatus() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.onboarding_title)) },
                navigationIcon = {
                    if (canNavigateBack) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                            )
                        }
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.onboarding_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            item {
                PermissionChecklistCard(
                    icon = Icons.Default.LocationOn,
                    title = stringResource(R.string.onboarding_perm_fine_title),
                    description = stringResource(R.string.onboarding_perm_fine_desc),
                    granted = status?.hasFineLocation == true,
                    actionLabel = stringResource(R.string.onboarding_action_grant),
                    onAction = {
                        fineLocationLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ),
                        )
                    },
                )
            }

            item {
                PermissionChecklistCard(
                    icon = Icons.Default.MyLocation,
                    title = stringResource(R.string.onboarding_perm_bg_title),
                    description = stringResource(R.string.onboarding_perm_bg_desc),
                    granted = status?.hasBackgroundLocation == true,
                    actionLabel =
                        if (status?.hasFineLocation == true) {
                            stringResource(R.string.onboarding_action_allow_always)
                        } else {
                            stringResource(R.string.onboarding_action_grant_fine_first)
                        },
                    onAction = {
                        if (status?.hasFineLocation != true) {
                            fineLocationLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                ),
                            )
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            showBackgroundDisclosureDialog = true
                        }
                    },
                )
            }

            item {
                PermissionChecklistCard(
                    icon = Icons.Default.Notifications,
                    title = stringResource(R.string.onboarding_perm_notif_title),
                    description = stringResource(R.string.onboarding_perm_notif_desc),
                    granted = status?.hasNotifications == true,
                    actionLabel = stringResource(R.string.onboarding_action_allow),
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            openAppNotificationSettings(context)
                        }
                    },
                )
            }

            item {
                PermissionChecklistCard(
                    icon = Icons.Default.Fullscreen,
                    title = stringResource(R.string.onboarding_perm_fsi_title),
                    description = stringResource(R.string.onboarding_perm_fsi_desc),
                    granted = status?.canUseFullScreenIntent == true,
                    actionLabel = stringResource(R.string.onboarding_action_enable),
                    onAction = { openFullScreenIntentSettings(context) },
                )
            }

            item {
                PermissionChecklistCard(
                    icon = Icons.Default.Schedule,
                    title = stringResource(R.string.onboarding_perm_exact_title),
                    description = stringResource(R.string.onboarding_perm_exact_desc),
                    granted = status?.canScheduleExactAlarms == true,
                    actionLabel = stringResource(R.string.onboarding_action_allow),
                    onAction = { openExactAlarmSettings(context) },
                )
            }

            item {
                PermissionChecklistCard(
                    icon = Icons.Default.BatteryChargingFull,
                    title = stringResource(R.string.onboarding_perm_battery_title),
                    description = stringResource(R.string.onboarding_perm_battery_desc),
                    granted = status?.isBatteryOptimizationIgnored == true,
                    actionLabel = stringResource(R.string.onboarding_action_open_settings),
                    onAction = { requestIgnoreBatteryOptimization(context) },
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                item {
                    PermissionChecklistCard(
                        icon = Icons.Default.Speed,
                        title = stringResource(R.string.onboarding_perm_activity_title),
                        description = stringResource(R.string.onboarding_perm_activity_desc),
                        granted = status?.hasActivityRecognition == true,
                        actionLabel = stringResource(R.string.onboarding_action_allow),
                        onAction = { showActivityDisclosureDialog = true },
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onOpenOemHelp,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Default.PhoneAndroid, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.oem_help_title))
                }
            }

            item {
                Button(
                    onClick = { viewModel.completeOnboarding(onCompleted) },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_continue),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            item {
                Text(
                    text = stringResource(R.string.safety_disclaimer_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }

    if (showBackgroundDisclosureDialog) {
        val showCommunityCopy =
            state.settings.communityStopsEnabled &&
                BuildConfig.SUPABASE_URL.isNotBlank() &&
                BuildConfig.SUPABASE_ANON_KEY.isNotBlank()
        AlertDialog(
            onDismissRequest = { showBackgroundDisclosureDialog = false },
            title = { Text(stringResource(R.string.onboarding_bg_disclosure_title)) },
            text = {
                Text(
                    text =
                        if (showCommunityCopy) {
                            stringResource(R.string.onboarding_bg_disclosure_body_with_community)
                        } else {
                            stringResource(R.string.onboarding_bg_disclosure_body)
                        },
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBackgroundDisclosureDialog = false
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            backgroundLocationLauncher.launch(
                                Manifest.permission.ACCESS_BACKGROUND_LOCATION,
                            )
                        }
                    },
                ) {
                    Text(stringResource(R.string.action_continue))
                }
            },
            dismissButton = {
                TextButton(onClick = { showBackgroundDisclosureDialog = false }) {
                    Text(stringResource(R.string.action_not_now))
                }
            },
        )
    }

    if (showActivityDisclosureDialog) {
        AlertDialog(
            onDismissRequest = { showActivityDisclosureDialog = false },
            title = { Text(stringResource(R.string.onboarding_activity_disclosure_title)) },
            text = { Text(stringResource(R.string.onboarding_activity_disclosure_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showActivityDisclosureDialog = false
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            activityRecognitionLauncher.launch(
                                Manifest.permission.ACTIVITY_RECOGNITION,
                            )
                        }
                    },
                ) {
                    Text(stringResource(R.string.action_continue))
                }
            },
            dismissButton = {
                TextButton(onClick = { showActivityDisclosureDialog = false }) {
                    Text(stringResource(R.string.action_not_now))
                }
            },
        )
    }
}

@Composable
private fun PermissionChecklistCard(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors =
            CardDefaults.cardColors(
                containerColor =
                    if (granted) {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
            ),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            if (granted) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = stringResource(R.string.cd_permission_granted),
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(28.dp),
                )
            } else {
                FilledTonalButton(onClick = onAction) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(actionLabel)
                }
            }
        }
    }
}

private fun openAppNotificationSettings(context: Context) {
    val intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
    runCatching { context.startActivity(intent) }
        .onFailure { openAppDetails(context) }
}

private fun openFullScreenIntentSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        val intent =
            Intent(
                Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                Uri.fromParts("package", context.packageName, null),
            )
        runCatching { context.startActivity(intent) }.onFailure { openAppDetails(context) }
    } else {
        openAppDetails(context)
    }
}

private fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val intent =
            Intent(
                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.fromParts("package", context.packageName, null),
            )
        runCatching { context.startActivity(intent) }.onFailure { openAppDetails(context) }
    } else {
        openAppDetails(context)
    }
}

fun requestIgnoreBatteryOptimization(context: Context) {
    val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    runCatching { context.startActivity(intent) }
        .onFailure { openAppDetails(context) }
}

fun openAppDetails(context: Context) {
    val intent =
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        )
    runCatching { context.startActivity(intent) }
}
