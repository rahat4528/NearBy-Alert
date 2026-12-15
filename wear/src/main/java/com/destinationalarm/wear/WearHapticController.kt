package com.destinationalarm.wear

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Watch wrist haptics with distinct signatures for APPROACHING vs ARRIVED.
 *
 * Uses USAGE_ALARM attributes so Wear OS allows vibrations through Do Not Disturb
 * ("Alarms only" priority). Note: System Theater Mode still suppresses screen-on
 * gestures by OS design and cannot be overridden programmatically.
 */
object WearHapticController {
    private const val ARRIVED_TIMEOUT_MS = 90_000L
    private const val ESCALATION_DELAY_MS = 10_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var hapticJob: Job? = null

    fun vibrateApproaching(
        context: Context,
        lowBattery: Boolean,
    ) {
        stopHaptics(context)
        val vibrator = resolveVibrator(context) ?: return
        // Distinct double-tap alert pulse so commuter recognizes "approaching" without looking
        val pattern =
            if (lowBattery) {
                longArrayOf(0L, 180L, 120L, 180L)
            } else {
                longArrayOf(0L, 180L, 120L, 180L, 650L, 180L, 120L, 180L)
            }
        val amplitudes =
            if (lowBattery) {
                intArrayOf(0, 180, 0, 180)
            } else {
                intArrayOf(0, 200, 0, 200, 0, 200, 0, 200)
            }
        vibrateOnce(vibrator, pattern, amplitudes, repeatIndex = -1)
    }

    fun startArrivedEscalatingVibration(
        context: Context,
        lowBattery: Boolean,
    ) {
        stopHaptics(context)
        val vibrator = resolveVibrator(context) ?: return
        hapticJob =
            scope.launch {
                val initialTimings = longArrayOf(0L, 450L, 200L, 600L, 250L)
                val initialAmps = intArrayOf(0, 175, 0, 195, 0)
                vibrateOnce(vibrator, initialTimings, initialAmps, repeatIndex = 0)

                delay(ESCALATION_DELAY_MS)
                val maxAmp = if (lowBattery) 215 else 255
                val escalatedTimings = longArrayOf(0L, 650L, 160L, 800L, 180L)
                val escalatedAmps = intArrayOf(0, maxAmp, 0, maxAmp, 0)
                vibrateOnce(vibrator, escalatedTimings, escalatedAmps, repeatIndex = 0)

                delay(ARRIVED_TIMEOUT_MS - ESCALATION_DELAY_MS)
                vibrator.cancel()
            }
    }

    fun stopHaptics(context: Context) {
        hapticJob?.cancel()
        hapticJob = null
        resolveVibrator(context)?.cancel()
    }

    private fun vibrateOnce(
        vibrator: Vibrator,
        timings: LongArray,
        amplitudes: IntArray,
        repeatIndex: Int,
    ) {
        val effect = VibrationEffect.createWaveform(timings, amplitudes, repeatIndex)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val attrs =
                VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_ALARM)
                    .build()
            vibrator.vibrate(effect, attrs)
        } else {
            @Suppress("DEPRECATION")
            val audioAttrs =
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            @Suppress("DEPRECATION")
            vibrator.vibrate(effect, audioAttrs)
        }
    }

    private fun resolveVibrator(context: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
}
