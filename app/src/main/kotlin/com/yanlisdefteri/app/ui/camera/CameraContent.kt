package com.yanlisdefteri.app.ui.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.camera.FrameHint
import com.yanlisdefteri.app.camera.FrameReport
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.AppIconButton
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.ConfirmDialog
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme
import com.yanlisdefteri.app.ui.theme.DarkAppColors
import com.yanlisdefteri.app.ui.theme.LightAppColors

private const val CHROME_SPAN = 3

/** Kamera ekranı vizör olduğu için iki temada da koyu kalır. */
internal val chromeColor = DarkAppColors.background
internal val onChromeColor = DarkAppColors.ink

class CameraActions(
    val close: () -> Unit = {},
    val done: () -> Unit = {},
    val shutter: () -> Unit = {},
    val toggleTorch: () -> Unit = {},
    val retry: () -> Unit = {},
    val requestPermission: () -> Unit = {},
    val openSettings: () -> Unit = {},
    val discard: () -> Unit = {},
)

@Composable
fun CameraContent(
    state: CameraUiState,
    permission: PermissionState,
    status: CameraStatus,
    frame: () -> FrameReport?,
    actions: CameraActions,
    modifier: Modifier = Modifier,
    preview: @Composable () -> Unit,
) {
    val ready = permission == PermissionState.GRANTED && status is CameraStatus.Ready
    Column(modifier.fillMaxSize().drawBehind { drawChrome() }) {
        CameraHeader(state, hasFlash = ready && (status as? CameraStatus.Ready)?.hasFlash == true, actions)
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            if (permission == PermissionState.GRANTED) {
                // Hata halinde de önizleme kalır; bağlantı açık kaldıkça CameraX kamera boşalınca kendisi açar.
                preview()
                Viewfinder(state, status, frame)
            } else {
                PermissionPanel(permission, actions)
            }
            ErrorBanner(state, actions.retry)
        }
        CameraBottomBar(state, ready, actions)
    }
    if (state.discardCount > 0) {
        ConfirmDialog(
            title = stringResource(R.string.camera_discard_title),
            message = stringResource(R.string.camera_discard_message, state.discardCount),
            confirmText = stringResource(R.string.camera_discard_confirm),
            dismissText = stringResource(R.string.camera_retry),
            onConfirm = actions.discard,
            onDismiss = actions.retry,
            destructive = true,
        )
    }
}

// Uygulama kökü alt ve yan boşluk bırakır; lacivert oraya taşar, taşanı pencere keser.
private fun DrawScope.drawChrome() {
    drawRect(chromeColor, topLeft = Offset(-size.width, 0f), size = Size(size.width * CHROME_SPAN, size.height * 2))
}

@Composable
private fun BoxScope.Viewfinder(
    state: CameraUiState,
    status: CameraStatus,
    frame: () -> FrameReport?,
) {
    if (status is CameraStatus.Failed) {
        Notice(stringResource(status.error.message))
    } else {
        FrameOverlay(frame, Modifier.fillMaxSize())
        HintPill(state.hint)
    }
}

@Composable
private fun CameraHeader(
    state: CameraUiState,
    hasFlash: Boolean,
    actions: CameraActions,
) {
    val title =
        when (state.mode) {
            CameraMode.NORMAL -> R.string.camera_title
            CameraMode.SINGLE_SHOT -> R.string.camera_title_solution
            CameraMode.RETAKE -> R.string.camera_title_retake
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 12.dp)
                .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIconButton(AppIcons.Close, stringResource(R.string.camera_close), actions.close, tint = onChromeColor)
        Text(
            text = stringResource(title),
            style = AppTheme.typography.titleLarge,
            color = onChromeColor,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        FlashToggle(visible = hasFlash, on = state.torchOn, onToggle = actions.toggleTorch)
    }
}

@Composable
private fun BoxScope.HintPill(hint: FrameHint?) {
    if (hint == null) return
    Text(
        text = stringResource(hint.message),
        style = AppTheme.typography.titleMedium,
        color = LightAppColors.ink,
        textAlign = TextAlign.Center,
        modifier =
            Modifier
                .align(Alignment.TopCenter)
                .padding(horizontal = 24.dp, vertical = 18.dp)
                .background(LightAppColors.light, RoundedCornerShape(12.dp))
                .padding(horizontal = 18.dp, vertical = 10.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun BoxScope.ErrorBanner(
    state: CameraUiState,
    onRetry: () -> Unit,
) {
    val error = state.error ?: return
    Column(
        modifier =
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(12.dp)
                .background(LightAppColors.light, RoundedCornerShape(14.dp))
                .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(error.message),
            style = AppTheme.typography.bodyMedium,
            color = LightAppColors.danger,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (state.canRetry) AppButton(stringResource(R.string.camera_retry), onRetry)
    }
}

@Composable
private fun PermissionPanel(
    permission: PermissionState,
    actions: CameraActions,
) {
    val blocked = permission == PermissionState.BLOCKED
    Notice(stringResource(if (blocked) R.string.camera_permission_blocked else R.string.camera_permission_message)) {
        AppButton(
            text = stringResource(if (blocked) R.string.camera_open_settings else R.string.camera_allow),
            onClick = if (blocked) actions.openSettings else actions.requestPermission,
            kind = ButtonKind.LIGHT,
        )
    }
}

@Composable
private fun Notice(
    message: String,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(chromeColor)
                .verticalScroll(rememberScrollState())
                .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(message, style = AppTheme.typography.bodyLarge, color = onChromeColor, textAlign = TextAlign.Center)
        action?.invoke()
    }
}

private val CameraError.message: Int
    get() =
        when (this) {
            CameraError.MISSING -> R.string.camera_error_missing
            CameraError.IN_USE -> R.string.camera_error_in_use
            CameraError.FAILED -> R.string.camera_error_failed
        }

private val CaptureError.message: Int
    get() =
        when (this) {
            CaptureError.CAPTURE -> R.string.camera_error_capture
            CaptureError.STORAGE -> R.string.camera_error_storage
            CaptureError.UNREADABLE -> R.string.camera_error_unreadable
            CaptureError.ADD -> R.string.camera_error_add
        }

private val FrameHint.message: Int
    get() =
        when (this) {
            FrameHint.DARK -> R.string.camera_hint_dark
            FrameHint.GLARE -> R.string.camera_hint_glare
            FrameHint.SMALL_TEXT -> R.string.camera_hint_small
            FrameHint.TILTED -> R.string.camera_hint_tilted
            FrameHint.NO_TEXT -> R.string.camera_hint_no_text
            FrameHint.READY -> R.string.camera_hint_ready
        }
