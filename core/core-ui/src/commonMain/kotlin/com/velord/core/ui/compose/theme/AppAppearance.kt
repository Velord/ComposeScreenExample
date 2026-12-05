package com.velord.core.ui.compose.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

val LocalAppAppearance = staticCompositionLocalOf<AppAppearance?> { null }

@Immutable
data class AppAppearance(
    val palette: AppPaletteAppearance,
    val haptic: AppHapticAppearance,
) {
    companion object {
        internal fun fromColorScheme(colorScheme: ColorScheme): AppAppearance = AppAppearance(
            palette = AppPaletteAppearance.fromColorScheme(colorScheme),
            haptic = AppHapticAppearance.DEFAULT
        )
    }
}

val MaterialTheme.appAppearance: AppAppearance
    @Composable get() = LocalAppAppearance.current ?: AppAppearance.fromColorScheme(colorScheme)
