package com.velord.ui.feature.demo.account.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.text.font.FontFamily
import com.velord.core.resource.AppString
import com.velord.core.resource.stringResource
import com.velord.core.ui.compose.preview.PreviewCombined
import com.velord.ui.feature.demo.account.previewGuestAuth

@Composable
fun AccountId(
    idState: State<String?>,
    label: String = stringResource(AppString.account_id),
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
    )
    SelectionContainer {
        Text(
            text = idState.value ?: stringResource(AppString.account_status_unavailable),
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        )
    }
}

@PreviewCombined
@Composable
private fun Preview() {
    Column {
        AccountId(rememberUpdatedState(previewGuestAuth.firebaseUserUid.value))
    }
}
