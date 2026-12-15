package com.destinationalarm.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.destinationalarm.app.domain.model.ThemeMode

private val DarkColorScheme =
    darkColorScheme(
        primary = Color(0xFF90CAF9),
        onPrimary = Color(0xFF002F6C),
        primaryContainer = Color(0xFF0D47A1),
        onPrimaryContainer = Color(0xFFD6E3FF),
        secondary = AlarmAmberDark,
        onSecondary = Color(0xFF281A00),
        secondaryContainer = Color(0xFF5C4300),
        onSecondaryContainer = AlarmAmberContainer,
        tertiary = Color(0xFF81C784),
        background = NightBackground,
        onBackground = NightOnSurface,
        surface = NightSurface,
        onSurface = NightOnSurface,
        surfaceVariant = NightSurfaceVariant,
        onSurfaceVariant = NightOnSurfaceVariant,
        error = Color(0xFFFFB4AB),
        errorContainer = Color(0xFF93000A),
    )

private val LightColorScheme =
    lightColorScheme(
        primary = TransitBlue,
        onPrimary = Color.White,
        primaryContainer = TransitBlueContainer,
        onPrimaryContainer = OnTransitBlueContainer,
        secondary = AlarmAmber,
        onSecondary = OnAlarmAmberContainer,
        secondaryContainer = AlarmAmberContainer,
        onSecondaryContainer = OnAlarmAmberContainer,
        tertiary = SafeGreen,
        background = DayBackground,
        onBackground = DayOnSurface,
        surface = DaySurface,
        onSurface = DayOnSurface,
        surfaceVariant = DaySurfaceVariant,
        onSurfaceVariant = DayOnSurfaceVariant,
        error = AlertRed,
        errorContainer = AlertRedContainer,
    )

@Composable
fun DestinationAlarmTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val useDark =
        when (themeMode) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
        }

    MaterialTheme(
        colorScheme = if (useDark) DarkColorScheme else LightColorScheme,
        typography = AppTypography,
        content = content,
    )
}
