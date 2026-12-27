package com.yanlisdefteri.app.ui.scan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.scan.FramePoint
import com.yanlisdefteri.app.scan.ScanState
import com.yanlisdefteri.app.ui.components.StatusBarIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

private const val PANEL_HEIGHT_SHARE = 0.8f
private const val SIDE_PANEL_SHARE = 0.5f

data class ScanActions(
    val onClose: () -> Unit,
    val onToggleTorch: () -> Unit,
    val onAnswer: (Boolean) -> Unit,
    val onDismiss: () -> Unit,
    val onOpenQuestion: (String) -> Unit,
    val onRequestPermission: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onRetryCamera: () -> Unit,
)

/** [preview] yalnız kamera hazırken çizilir; [torchOn] flaş yoksa null olur. */
@Composable
fun ScanScreen(
    camera: CameraStatus,
    state: ScanState,
    markers: List<FramePoint>?,
    torchOn: Boolean?,
    actions: ScanActions,
    modifier: Modifier = Modifier,
    preview: @Composable (Modifier) -> Unit,
) {
    StatusBarIcons(darkIcons = false)
    Column(modifier.fillMaxSize().background(AppTheme.colors.background)) {
        ScanHeader(
            torchOn = torchOn.takeIf { camera == CameraStatus.READY },
            onClose = actions.onClose,
            onToggleTorch = actions.onToggleTorch,
        )
        val body = Modifier.weight(1f).fillMaxWidth()
        if (camera == CameraStatus.READY) {
            ScanBody(state, markers, actions, body, preview)
        } else {
            CameraMessage(camera, actions, body)
        }
    }
}

@Composable
private fun ScanBody(
    state: ScanState,
    markers: List<FramePoint>?,
    actions: ScanActions,
    modifier: Modifier,
    preview: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints(modifier.clipToBounds().background(Color.Black)) {
        preview(Modifier.fillMaxSize())
        CodeMarkers(markers, Modifier.fillMaxSize())
        when (state) {
            is ScanState.Searching -> {
                ScanHint(state.notice, Modifier.align(Alignment.BottomCenter))
            }

            is ScanState.Found -> {
                // Yatayda panel yana alınır ki karekod görünür kalsın.
                val panel =
                    if (maxWidth > maxHeight) {
                        Modifier.align(Alignment.CenterEnd).width(maxWidth * SIDE_PANEL_SHARE).fillMaxHeight()
                    } else {
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = maxHeight * PANEL_HEIGHT_SHARE)
                    }
                val shape =
                    if (maxWidth > maxHeight) {
                        RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp)
                    } else {
                        RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                    }
                Box(panel.background(AppTheme.colors.surface, shape)) { QuestionPanel(state, actions) }
            }
        }
    }
}
