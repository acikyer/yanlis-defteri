package com.yanlisdefteri.app.ui.camera

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.camera.FrameReport
import com.yanlisdefteri.app.camera.mapToView
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme
import com.yanlisdefteri.app.ui.theme.LightAppColors

private const val DISABLED_ALPHA = 0.4f

@Composable
internal fun FlashToggle(
    visible: Boolean,
    on: Boolean,
    onToggle: () -> Unit,
) {
    if (!visible) {
        // Flaş yokken başlık yine ortada kalsın.
        Spacer(Modifier.size(48.dp))
        return
    }
    val label = stringResource(R.string.camera_flash)
    val value = stringResource(if (on) R.string.camera_flash_on else R.string.camera_flash_off)
    Box(
        modifier =
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .toggleable(value = on, role = Role.Switch, onValueChange = { onToggle() })
                .semantics {
                    contentDescription = label
                    stateDescription = value
                },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            AppIcons.Flash,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = if (on) LightAppColors.highlight else onChromeColor,
        )
    }
}

@Composable
internal fun CameraBottomBar(
    state: CameraUiState,
    ready: Boolean,
    actions: CameraActions,
) {
    val normal = state.mode == CameraMode.NORMAL
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            if (normal) CaptureCount(state)
        }
        ShutterButton(enabled = ready && !state.capturing && !state.locked, onClick = actions.shutter)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            if (normal) {
                AppButton(
                    text = stringResource(R.string.camera_done),
                    onClick = actions.done,
                    kind = ButtonKind.LIGHT,
                    enabled = !state.capturing,
                )
            }
        }
    }
}

@Composable
private fun CaptureCount(state: CameraUiState) {
    state.thumbnail?.let {
        Image(
            bitmap = it,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.padding(end = 8.dp).size(48.dp, 58.dp).clip(RoundedCornerShape(8.dp)),
        )
    }
    Text(
        text = stringResource(R.string.camera_count, state.count),
        style = AppTheme.typography.bodyMedium,
        color = onChromeColor,
    )
}

@Composable
private fun ShutterButton(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val label = stringResource(R.string.camera_shutter)
    Box(
        modifier =
            Modifier
                .size(80.dp)
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .clip(CircleShape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = label }
                .border(4.dp, LightAppColors.light, CircleShape)
                .padding(8.dp)
                .background(LightAppColors.brand, CircleShape),
    )
}

/** Bulunan yazı bloğunun dört köşesini önizlemenin üstüne çizer. */
@Composable
internal fun FrameOverlay(
    frame: () -> FrameReport?,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.fillMaxSize()) {
        val report = frame() ?: return@Canvas
        if (report.corners.isEmpty()) return@Canvas
        val points =
            report.corners.map {
                val mapped = mapToView(it, report.width, report.height, size.width, size.height)
                Offset(mapped.x, mapped.y)
            }
        val path =
            Path().apply {
                moveTo(points[0].x, points[0].y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
                close()
            }
        drawPath(path, LightAppColors.brand, style = Stroke(3.dp.toPx()))
        points.forEach {
            drawCircle(LightAppColors.light, radius = 9.dp.toPx(), center = it)
            drawCircle(LightAppColors.brand, radius = 9.dp.toPx(), center = it, style = Stroke(3.dp.toPx()))
        }
    }
}
