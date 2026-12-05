package com.velord.core.ui.compose.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.velord.core.ui.compose.theme.color.AppColorTokens

@Immutable
data class AppPaletteAppearance(
    val selectedNavigationColor: Color,
    val unselectedNavigationColor: Color,
) {
    companion object {
        internal fun fromColorScheme(
            colorScheme: ColorScheme,
        ): AppPaletteAppearance = AppPaletteAppearance(
            selectedNavigationColor = AppColorTokens.NavigationSelected,
            unselectedNavigationColor = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        )
    }
}
