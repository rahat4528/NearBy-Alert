package com.destinationalarm.app.ui.alarm

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlarmOff
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.destinationalarm.app.R
import com.destinationalarm.app.data.alarm.AlarmStateHolder
import com.destinationalarm.app.domain.model.AppSettings
import com.destinationalarm.app.domain.model.ThemeMode
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.domain.util.DistanceCalculator
import com.destinationalarm.app.service.AlarmPlaybackService
import com.destinationalarm.app.ui.i18n.localizedFor
import com.destinationalarm.app.ui.theme.DestinationAlarmTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class AlarmActivity : ComponentActivity() {
    @Inject lateinit var alarmStateHolder: AlarmStateHolder

    @Inject lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockScreenBehavior()
        enableEdgeToEdge()

        val defaultStopName = getString(R.string.alarm_default_stop)
        val initialName =
            intent?.getStringExtra(AlarmPlaybackService.EXTRA_DESTINATION_NAME)
                ?.takeIf { it.isNotBlank() } ?: defaultStopName
        val initialAddress = intent?.getStringExtra(AlarmPlaybackService.EXTRA_DESTINATION_ADDRESS).orEmpty()
        val initialDistance = intent?.getDoubleExtra(AlarmPlaybackService.EXTRA_DISTANCE_METERS, 0.0) ?: 0.0
        val initialTest = intent?.getBooleanExtra(AlarmPlaybackService.EXTRA_IS_TEST_ALARM, false) ?: false

        setContent {
            val runtime by alarmStateHolder.state.collectAsStateWithLifecycle()
            val settings by settingsRepository.settings.collectAsStateWithLifecycle(
                initialValue = AppSettings(),
            )
            // Stopped or snoozed from the notification or watch: do not leave a dead alarm on screen.
            var hasRung by remember { mutableStateOf(false) }
            LaunchedEffect(runtime.isRinging) {
                if (runtime.isRinging) {
                    hasRung = true
                } else if (hasRung) {
                    finish()
                }
            }
            val name = runtime.destinationName.ifBlank { initialName }
            val address = runtime.destinationAddress.ifBlank { initialAddress }
            val distance = if (runtime.isRinging) runtime.distanceMeters else initialDistance
            val isTest = if (runtime.isRinging) runtime.isTestAlarm else initialTest
            val baseContext = LocalContext.current
            val localizedContext =
                remember(settings.language, baseContext) {
                    baseContext.localizedFor(settings.language)
                }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedContext.resources.configuration,
            ) {
                DestinationAlarmTheme(themeMode = ThemeMode.DARK) {
                    LockScreenAlarmContent(
                        destinationName = name,
                        destinationAddress = address,
                        distanceMeters = distance,
                        elapsedSeconds = runtime.elapsedSeconds,
                        isEscalated = runtime.isEscalated,
                        isTestAlarm = isTest,
                        onStopAlarm = ::handleStopAlarm,
                        onSnoozeOneMinute = ::handleSnooze,
                    )
                }
            }
        }
    }

    private fun configureLockScreenBehavior() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun handleStopAlarm() {
        val stopIntent =
            Intent(this, AlarmPlaybackService::class.java).apply {
                action = AlarmPlaybackService.ACTION_STOP_ALARM
            }
        startService(stopIntent)
        requestUnlockAndFinish()
    }

    private fun handleSnooze() {
        val snoozeIntent =
            Intent(this, AlarmPlaybackService::class.java).apply {
                action = AlarmPlaybackService.ACTION_SNOOZE_1M
            }
        startService(snoozeIntent)
        finish()
    }

    private fun requestUnlockAndFinish() {
        val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        if (keyguard.isKeyguardLocked) {
            keyguard.requestDismissKeyguard(this, null)
        }
        finish()
    }
}

@Composable
private fun LockScreenAlarmContent(
    destinationName: String,
    destinationAddress: String,
    distanceMeters: Double,
    elapsedSeconds: Long,
    isEscalated: Boolean,
    isTestAlarm: Boolean,
    onStopAlarm: () -> Unit,
    onSnoozeOneMinute: () -> Unit,
) {
    val pulseTransition = rememberInfiniteTransition(label = "alarm_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = if (isEscalated) 380 else 700),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "pulse_scale",
    )

    val bgBrush =
        if (isEscalated) {
            Brush.verticalGradient(listOf(Color(0xFF4A0007), Color(0xFF1A0004)))
        } else {
            Brush.verticalGradient(listOf(Color(0xFF0A1D3B), Color(0xFF070C14)))
        }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(bgBrush)
                .padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Surface(
            color = if (isEscalated) Color(0xFFD32F2F) else Color(0xFFFFB300),
            shape = RoundedCornerShape(50),
        ) {
            Text(
                text =
                    when {
                        isTestAlarm -> stringResource(R.string.alarm_badge_test)
                        isEscalated -> stringResource(R.string.alarm_badge_escalated, elapsedSeconds.toInt())
                        else -> stringResource(R.string.alarm_badge_approaching)
                    },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (isEscalated) Color.White else Color(0xFF281A00),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(116.dp)
                        .scale(pulseScale)
                        .background(
                            color =
                                if (isEscalated) {
                                    Color(0xFFD32F2F).copy(alpha = 0.28f)
                                } else {
                                    Color(0xFFFFB300).copy(alpha = 0.22f)
                                },
                            shape = CircleShape,
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = if (isEscalated) Color(0xFFFF8A80) else Color(0xFFFFCA28),
                    modifier = Modifier.size(60.dp),
                )
            }

            Text(
                text = destinationName,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                textAlign = TextAlign.Center,
            )

            if (destinationAddress.isNotBlank()) {
                Text(
                    text = destinationAddress,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFFB0BEC5),
                    textAlign = TextAlign.Center,
                )
            }

            Surface(
                color = Color.White.copy(alpha = 0.1f),
                shape = RoundedCornerShape(16.dp),
            ) {
                val formattedDist = DistanceCalculator.formatDistance(distanceMeters)
                Text(
                    text =
                        if (isTestAlarm) {
                            stringResource(R.string.alarm_distance_test, formattedDist)
                        } else {
                            stringResource(R.string.alarm_distance_real, formattedDist)
                        },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFFCA28),
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Button(
                onClick = onStopAlarm,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(74.dp),
                shape = RoundedCornerShape(20.dp),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF2E7D32),
                        contentColor = Color.White,
                    ),
            ) {
                Icon(
                    imageVector = Icons.Default.AlarmOff,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.alarm_stop_button),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            OutlinedButton(
                onClick = onSnoozeOneMinute,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(62.dp),
                shape = RoundedCornerShape(18.dp),
                colors =
                    ButtonDefaults.outlinedButtonColors(
                        contentColor = Color.White,
                    ),
            ) {
                Icon(
                    imageVector = Icons.Default.Snooze,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.alarm_snooze_button),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
