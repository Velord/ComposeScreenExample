package com.velord.ui.feature.demo.account.component

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.velord.core.resource.Res
import com.velord.core.resource.ic_account_billing
import com.velord.core.ui.compose.preview.PreviewCombined
import org.jetbrains.compose.resources.painterResource

@Composable
internal fun AccountDemoIcon() {
    Icon(
        painter = painterResource(Res.drawable.ic_account_billing),
        contentDescription = null,
        modifier = Modifier.size(32.dp),
        tint = MaterialTheme.colorScheme.primary,
    )
}

@PreviewCombined
@Composable
private fun Preview() {
    AccountDemoIcon()
}
