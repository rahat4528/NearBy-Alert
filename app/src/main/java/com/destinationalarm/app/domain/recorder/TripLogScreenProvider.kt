package com.destinationalarm.app.domain.recorder

import androidx.compose.runtime.Composable

/**
 * Provides the debug-only Trip Log UI; release builds bind a no-op stub.
 */
interface TripLogScreenProvider {
    val isAvailable: Boolean

    @Composable
    fun Content(onNavigateBack: () -> Unit)
}
