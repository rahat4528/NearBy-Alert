package com.destinationalarm.app.ui.settings

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.destinationalarm.app.R
import com.destinationalarm.app.domain.model.AppLanguage
import com.destinationalarm.app.domain.model.DistanceUnit
import com.destinationalarm.app.domain.model.MapProviderPreference
import com.destinationalarm.app.domain.model.ThemeMode
import com.destinationalarm.app.domain.model.VibrationPattern
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    onOpenOnboarding: () -> Unit,
    onOpenOemHelp: () -> Unit,
    onOpenTripLog: (() -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = state.settings
    val context = LocalContext.current

    val defaultToneTitle = stringResource(R.string.settings_default_alarm_tone)
    val pickerTitle = stringResource(R.string.settings_select_tone_title)

    val ringtonePickerLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult(),
        ) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val uri: Uri? =
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        result.data?.getParcelableExtra(
                            RingtoneManager.EXTRA_RINGTONE_PICKED_URI,
                            Uri::class.java,
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
                    }
                val title =
                    uri?.let {
                        RingtoneManager.getRingtone(context, it)?.getTitle(context)
                    } ?: defaultToneTitle
                viewModel.setAlarmTone(uri?.toString(), title)
            }
        }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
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
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Button(
                    onClick = viewModel::triggerTestAlarm,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.home_test_alarm),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            item {
                SettingsSectionCard(title = stringResource(R.string.settings_section_alarm)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_alarm_tone),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = settings.alarmToneTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                val intent =
                                    Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                        putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                        putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, pickerTitle)
                                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                        settings.alarmToneUri?.let {
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(it))
                                        }
                                    }
                                ringtonePickerLauncher.launch(intent)
                            },
                        ) {
                            Icon(Icons.Default.MusicNote, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.settings_change))
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.settings_volume, settings.alarmVolumePercent),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Slider(
                        value = settings.alarmVolumePercent / 100f,
                        onValueChange = { viewModel.setAlarmVolumePercent((it * 100).roundToInt()) },
                        valueRange = 0.2f..1.0f,
                    )

                    Text(
                        text = stringResource(R.string.settings_vibration_pattern),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        VibrationPattern.entries.forEach { pattern ->
                            val label =
                                when (pattern) {
                                    VibrationPattern.STRONG_PULSE -> stringResource(R.string.settings_vib_strong)
                                    VibrationPattern.CONTINUOUS -> stringResource(R.string.settings_vib_continuous)
                                    VibrationPattern.GENTLE -> stringResource(R.string.settings_vib_gentle)
                                    VibrationPattern.OFF -> stringResource(R.string.settings_vib_off)
                                }
                            FilterChip(
                                selected = settings.vibrationPattern == pattern,
                                onClick = { viewModel.setVibrationPattern(pattern) },
                                label = { Text(label) },
                            )
                        }
                    }

                    SettingsToggleRow(
                        title = stringResource(R.string.settings_gradual_title),
                        subtitle = stringResource(R.string.settings_gradual_sub),
                        checked = settings.gradualVolumeIncrease,
                        onCheckedChange = viewModel::setGradualVolume,
                    )

                    SettingsToggleRow(
                        title = stringResource(R.string.settings_prewarning_title),
                        subtitle = stringResource(R.string.settings_prewarning_sub),
                        checked = settings.preWarningEnabled,
                        onCheckedChange = viewModel::setPreWarningEnabled,
                    )
                }
            }

            item {
                SettingsSectionCard(title = stringResource(R.string.settings_section_display)) {
                    Text(
                        text = stringResource(R.string.settings_language),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = settings.language == AppLanguage.ENGLISH,
                            onClick = { viewModel.setLanguage(AppLanguage.ENGLISH) },
                            label = { Text(stringResource(R.string.settings_lang_en)) },
                        )
                        FilterChip(
                            selected = settings.language == AppLanguage.BANGLA,
                            onClick = { viewModel.setLanguage(AppLanguage.BANGLA) },
                            label = { Text(stringResource(R.string.settings_lang_bn)) },
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.settings_theme),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val label =
                                when (mode) {
                                    ThemeMode.SYSTEM -> stringResource(R.string.settings_theme_system)
                                    ThemeMode.DARK -> stringResource(R.string.settings_theme_dark)
                                    ThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
                                }
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = { Text(label) },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.settings_units),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DistanceUnit.entries.forEach { unit ->
                            val label =
                                when (unit) {
                                    DistanceUnit.AUTO_METRIC -> stringResource(R.string.settings_unit_auto)
                                    DistanceUnit.METERS_ONLY -> stringResource(R.string.settings_unit_meters)
                                    DistanceUnit.KILOMETERS_ONLY -> stringResource(R.string.settings_unit_km)
                                }
                            FilterChip(
                                selected = settings.distanceUnit == unit,
                                onClick = { viewModel.setDistanceUnit(unit) },
                                label = { Text(label) },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.settings_map_provider),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected =
                                settings.mapProvider == MapProviderPreference.OPEN_STREET_MAP ||
                                    settings.mapProvider == MapProviderPreference.AUTO,
                            onClick = { viewModel.setMapProvider(MapProviderPreference.OPEN_STREET_MAP) },
                            label = { Text(stringResource(R.string.settings_map_osm)) },
                        )
                        FilterChip(
                            selected = settings.mapProvider == MapProviderPreference.GOOGLE_MAPS,
                            onClick = { viewModel.setMapProvider(MapProviderPreference.GOOGLE_MAPS) },
                            label = {
                                Text(
                                    if (state.hasGoogleMapsKey) {
                                        stringResource(R.string.settings_map_google)
                                    } else {
                                        stringResource(R.string.settings_map_google_no_key)
                                    },
                                )
                            },
                        )
                    }
                }
            }

            item {
                SettingsSectionCard(title = stringResource(R.string.settings_section_community)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_community_toggle),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.settings_community_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = settings.communityStopsEnabled,
                            onCheckedChange = viewModel::setCommunityStopsEnabled,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text =
                            stringResource(
                                R.string.settings_community_contributions,
                                settings.communityContributionCount,
                            ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    if (settings.communityStopsEnabled) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = viewModel::syncCommunityStopsNow,
                            enabled = !state.isSyncingCommunityStops,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.DirectionsBus, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text =
                                    if (state.isSyncingCommunityStops) {
                                        stringResource(R.string.settings_community_syncing)
                                    } else {
                                        stringResource(R.string.settings_community_sync_now)
                                    },
                            )
                        }
                        state.lastSyncWasOnline?.let { online ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text =
                                    if (online) {
                                        stringResource(
                                            R.string.settings_community_synced,
                                            state.lastSyncUpdatedCount ?: 0,
                                            state.lastSyncUploadedCount ?: 0,
                                        )
                                    } else {
                                        stringResource(R.string.settings_community_offline)
                                    },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                SettingsSectionCard(title = stringResource(R.string.settings_section_reliability)) {
                    OutlinedButton(
                        onClick = onOpenOnboarding,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.settings_permissions_checklist))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onOpenOemHelp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.PhoneAndroid, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.oem_help_title))
                    }
                    if (onOpenTripLog != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onOpenTripLog,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.BugReport, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.settings_debug_trip_log))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(2.dp))
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
