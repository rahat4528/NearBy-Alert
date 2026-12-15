package com.destinationalarm.wear

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import com.destinationalarm.shared.wear.WearCommandType
import com.destinationalarm.shared.wear.WearTripEventType
import java.util.Locale
import kotlin.math.roundToInt

class WearMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted =
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    101,
                )
            }
        }

        setContent {
            MaterialTheme {
                val state by WearStateStore.uiState.collectAsStateWithLifecycle()
                WearCompanionScreen(
                    state = state,
                    onStopClick = {
                        WearHapticController.stopHaptics(this)
                        WearOngoingNotificationHelper.cancelTripNotification(this)
                        val tripId = state.tripId
                        WearStateStore.markLocalDismissed()
                        WearPhoneCommandSender.sendCommand(this, tripId, WearCommandType.STOP_ALARM)
                    },
                    onSnoozeClick = {
                        WearHapticController.stopHaptics(this)
                        WearOngoingNotificationHelper.cancelTripNotification(this)
                        WearPhoneCommandSender.sendCommand(this, state.tripId, WearCommandType.SNOOZE_1M)
                    },
                )
            }
        }
    }
}

@Composable
private fun WearCompanionScreen(
    state: WearTripUiState,
    onStopClick: () -> Unit,
    onSnoozeClick: () -> Unit,
) {
    Scaffold(
        timeText = { TimeText() },
    ) {
        if (!state.isTripActive) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colors.background)
                        .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.wear_standby_title),
                        style = MaterialTheme.typography.title3,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.wear_standby_subtitle),
                        style = MaterialTheme.typography.caption2,
                        color = MaterialTheme.colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            return@Scaffold
        }

        ScalingLazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colors.background)
                    .padding(horizontal = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item { Spacer(modifier = Modifier.height(14.dp)) }

            item {
                val statusLabel =
                    when {
                        !state.isPhoneConnected -> stringResource(R.string.wear_status_disconnected)
                        state.eventType == WearTripEventType.ARRIVED -> stringResource(R.string.wear_status_arrived)
                        state.eventType == WearTripEventType.APPROACHING ->
                            stringResource(R.string.wear_status_approaching)
                        else -> stringResource(R.string.wear_status_tracking)
                    }
                val badgeColor =
                    when {
                        !state.isPhoneConnected || state.eventType == WearTripEventType.ARRIVED ->
                            MaterialTheme.colors.error
                        state.eventType == WearTripEventType.APPROACHING -> Color(0xFFD97706)
                        else -> MaterialTheme.colors.primary
                    }
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.caption1,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor,
                    textAlign = TextAlign.Center,
                )
            }

            item {
                Text(
                    text = state.destinationName.ifBlank { stringResource(R.string.app_name) },
                    style = MaterialTheme.typography.title2,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }

            item {
                val distanceText =
                    state.remainingMeters?.let { meters ->
                        val rounded = meters.roundToInt().coerceAtLeast(0)
                        if (rounded < 1_000) {
                            stringResource(R.string.wear_distance_m, rounded)
                        } else {
                            String.format(Locale.US, "%.1f km left", rounded / 1000.0)
                        }
                    } ?: stringResource(R.string.wear_waiting_gps)
                Text(
                    text = distanceText,
                    style = MaterialTheme.typography.title3,
                    color = MaterialTheme.colors.secondary,
                    textAlign = TextAlign.Center,
                )
            }

            if (state.batteryPercent <= 15 && !state.isCharging) {
                item {
                    Text(
                        text = stringResource(R.string.wear_battery_low, state.batteryPercent),
                        style = MaterialTheme.typography.caption3,
                        color = MaterialTheme.colors.error,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            state.warningBanner?.let { warning ->
                item {
                    Text(
                        text = warning,
                        style = MaterialTheme.typography.caption3,
                        color = MaterialTheme.colors.error,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(6.dp)) }

            item {
                Button(
                    onClick = onStopClick,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                    colors = ButtonDefaults.buttonColors(backgroundColor = MaterialTheme.colors.error),
                ) {
                    Text(
                        text = stringResource(R.string.wear_stop),
                        style = MaterialTheme.typography.title3,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            if (state.eventType == WearTripEventType.ARRIVED) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Chip(
                        onClick = onSnoozeClick,
                        label = { Text(stringResource(R.string.wear_snooze)) },
                        colors = ChipDefaults.secondaryChipColors(),
                    )
                }
            }
        }
    }
}
