package com.velord.ui.feature.camerarecording.component.videoQuality

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import com.velord.core.resource.AppString
import com.velord.core.resource.stringResource
import com.velord.core.ui.compose.preview.PreviewCombined
import com.velord.model.camera.config.CameraVideoQuality
import com.velord.ui.feature.camerarecording.viewModel.CameraRecordingUiState

@Composable
internal fun CameraVideoQualityChooser(
    uiState: CameraRecordingUiState,
    onVideoQualityChange: (CameraVideoQuality) -> Unit,
) {
    val expandedState = remember { mutableStateOf(false) }
    val label = stringResource(AppString.video_quality)

    Box(contentAlignment = Alignment.Center) {
        CameraVideoQualityTrigger(
            quality = uiState.videoQuality,
            isEnabled = uiState.isRecordingStarted.not(),
            contentDescription = label,
            onClick = { expandedState.value = true },
        )
        CameraVideoQualityMenu(
            expanded = expandedState.value,
            selectedQuality = uiState.videoQuality,
            onDismissRequest = { expandedState.value = false },
            onQualityClick = { quality ->
                expandedState.value = false
                onVideoQualityChange(quality)
            },
        )
    }
}

@PreviewCombined
@Composable
private fun Preview() {
    CameraVideoQualityChooser(
        uiState = CameraRecordingUiState.DEFAULT,
        onVideoQualityChange = {},
    )
}
