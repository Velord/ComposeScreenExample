package com.velord.ui.feature.camerarecording.component.button

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.velord.core.resource.AppString
import com.velord.core.resource.stringResource
import com.velord.core.ui.compose.preview.PreviewCombined
import com.velord.ui.feature.camerarecording.viewModel.CameraRecordingUiState

private val RING_HIGHLIGHT = Color(0xFFE5CBFF)
private val RING_SHADOW = Color(0xFF8E54EC)
private val STOP_COLOR = Color(0xFFE53935)
private val START_COLOR = Color(0xFFF7F4FD)
private const val DISABLED_CONTENT_ALPHA = 0.7f

@Composable
internal fun StartStopRecordingButton(
    uiState: CameraRecordingUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasRequiredPermission = uiState.hasRequiredPermission()
    val isRecording = uiState.isRecordingStarted

    StartStopRecordingButtonSurface(
        isRecording = isRecording,
        hasRequiredPermission = hasRequiredPermission,
        actionLabel = startStopRecordingLabel(isRecording = isRecording),
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
private fun startStopRecordingLabel(isRecording: Boolean): String = if (isRecording) {
    stringResource(AppString.stop_recording)
} else {
    stringResource(AppString.start_recording)
}

@Composable
private fun StartStopRecordingButtonSurface(
    isRecording: Boolean,
    hasRequiredPermission: Boolean,
    actionLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accentPurple = Color(0xFFC09FF8)
    val ringGradient = createRecordingButtonRingGradient(accentPurple = accentPurple)

    Box(
        modifier = modifier
            .size(82.dp)
            .clip(CircleShape)
            .clickable(enabled = hasRequiredPermission, onClick = onClick)
            .semantics { contentDescription = actionLabel }
            .graphicsLayer {
                alpha = recordingButtonContentAlpha(hasRequiredPermission = hasRequiredPermission)
            },
        contentAlignment = Alignment.Center,
    ) {
        RecordingButtonGlow(accentPurple = accentPurple)
        RecordingButtonRing(
            isRecording = isRecording,
            ringGradient = ringGradient,
        )
    }
}

private fun createRecordingButtonRingGradient(accentPurple: Color): Brush = Brush.sweepGradient(
    listOf(
        RING_HIGHLIGHT,
        accentPurple,
        RING_SHADOW,
        RING_HIGHLIGHT,
    ),
)

private fun recordingButtonContentAlpha(
    hasRequiredPermission: Boolean,
) = if (hasRequiredPermission) {
    1f
} else {
    DISABLED_CONTENT_ALPHA
}

@Composable
private fun RecordingButtonGlow(accentPurple: Color) {
    Box(
        modifier = Modifier
            .size(82.dp)
            .clip(CircleShape)
            .background(accentPurple.copy(alpha = 0.22f)),
    )
    Box(
        modifier = Modifier
            .size(74.dp)
            .clip(CircleShape)
            .background(accentPurple.copy(alpha = 0.34f)),
    )
}

@Composable
private fun RecordingButtonRing(
    isRecording: Boolean,
    ringGradient: Brush,
) {
    Box(
        modifier = Modifier
            .size(68.dp)
            .clip(CircleShape)
            .border(BorderStroke(3.5.dp, ringGradient), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (isRecording) {
            RecordingButtonStopContent()
        } else {
            RecordingButtonStartContent()
        }
    }
}

@Composable
private fun RecordingButtonStopContent() {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(STOP_COLOR),
    )
}

@Composable
private fun RecordingButtonStartContent() {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(START_COLOR),
    )
}

@PreviewCombined
@Composable
private fun Preview() {
    StartStopRecordingButton(
        uiState = CameraRecordingUiState.DEFAULT,
        onClick = {},
    )
}
