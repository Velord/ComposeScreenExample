package com.velord.core.ui.compose.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

@Immutable
data class AppHapticAppearance(val navigationSelection: HapticFeedbackType) {

    fun navigationSelectionFor(
        isAlreadySelected: Boolean,
    ): HapticFeedbackType? = navigationSelection.takeUnless { isAlreadySelected }

    companion object {
        val DEFAULT = AppHapticAppearance(
            navigationSelection = HapticFeedbackType.ContextClick
        )
    }
}
