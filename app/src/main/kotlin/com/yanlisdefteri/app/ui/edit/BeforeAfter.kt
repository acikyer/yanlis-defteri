package com.yanlisdefteri.app.ui.edit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.bottomLine
import com.yanlisdefteri.app.ui.components.topLine
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme
import kotlin.math.roundToInt

private const val KEY_STEP = 0.1f
private const val START_SPLIT = 0.5f
private val HandleSize = 48.dp
private const val BEFORE_LABEL_ARGB = 0xD90D1230
private val BeforeLabel = Color(BEFORE_LABEL_ARGB)

@Composable
internal fun BeforeAfter(
    state: EditUiState.Ready,
    onEvent: (EditEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val line = AppTheme.colors.line
    Box(
        modifier
            .background(AppTheme.colors.surface)
            .topLine(line)
            .bottomLine(line)
            .padding(vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        val preview = state.preview
        if (preview != null) CompareSlider(preview)
        if (state.rendering) Progress(Modifier.align(if (preview == null) Alignment.Center else Alignment.TopEnd))
        if (state.previewFailed) PreviewFailed(onEvent)
    }
}

@Composable
private fun Progress(modifier: Modifier) {
    val label = stringResource(R.string.edit_preview_loading)
    CircularProgressIndicator(
        modifier
            .padding(12.dp)
            .size(32.dp)
            .background(AppTheme.colors.surface, CircleShape)
            .padding(4.dp)
            .semantics { contentDescription = label },
        strokeWidth = 3.dp,
    )
}

@Composable
private fun PreviewFailed(onEvent: (EditEvent) -> Unit) {
    Column(
        Modifier.padding(24.dp).background(AppTheme.colors.surface, RoundedCornerShape(14.dp)).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.edit_preview_failed), style = AppTheme.typography.bodyMedium, color = AppTheme.colors.ink)
        AppButton(stringResource(R.string.edit_retry), { onEvent(EditEvent.Retry) }, kind = ButtonKind.TONAL)
    }
}

@Composable
private fun CompareSlider(preview: EditPreview) {
    var split by rememberSaveable { mutableFloatStateOf(START_SPLIT) }
    val label = stringResource(R.string.edit_before_after)
    val background = AppTheme.colors.surface
    val accent = AppTheme.colors.brand
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(split, 0f..1f)
                setProgress {
                    split = it.coerceIn(0f, 1f)
                    true
                }
            }.onKeyEvent {
                val step =
                    when (it.key) {
                        Key.DirectionLeft -> -KEY_STEP
                        Key.DirectionRight -> KEY_STEP
                        else -> return@onKeyEvent false
                    }
                if (it.type == KeyEventType.KeyDown) split = (split + step).coerceIn(0f, 1f)
                true
            }.focusable()
            .pointerInput(Unit) { detectTapGestures { split = (it.x / size.width).coerceIn(0f, 1f) } }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ -> split = (change.position.x / size.width).coerceIn(0f, 1f) }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val x = size.width * split
            drawFitted(preview.after)
            clipRect(right = x) {
                drawRect(background)
                drawFitted(preview.before)
            }
            drawRect(accent, Offset(x - 2.dp.toPx(), 0f), Size(4.dp.toPx(), size.height))
        }
        Handle(Modifier.align(Alignment.CenterStart).offset { handleOffset(constraints.maxWidth, split) })
        SideLabel(stringResource(R.string.edit_before), BeforeLabel, Modifier.align(Alignment.BottomStart))
        SideLabel(stringResource(R.string.edit_after), accent, Modifier.align(Alignment.BottomEnd))
    }
}

private fun Density.handleOffset(
    width: Int,
    split: Float,
): IntOffset {
    val handle = HandleSize.roundToPx()
    return IntOffset((width * split - handle / 2f).roundToInt().coerceIn(0, (width - handle).coerceAtLeast(0)), 0)
}

private fun DrawScope.drawFitted(image: ImageBitmap) {
    val scale = minOf(size.width / image.width, size.height / image.height)
    val fitted = IntSize((image.width * scale).roundToInt(), (image.height * scale).roundToInt())
    val origin = IntOffset(((size.width - fitted.width) / 2).roundToInt(), ((size.height - fitted.height) / 2).roundToInt())
    drawImage(image, dstOffset = origin, dstSize = fitted)
}

@Composable
private fun Handle(modifier: Modifier) {
    val colors = AppTheme.colors
    Row(
        modifier.size(HandleSize).background(colors.brand, CircleShape).border(2.dp, colors.onBrand, CircleShape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(AppIcons.Back, AppIcons.Next).forEach {
            Icon(it, contentDescription = null, modifier = Modifier.padding(start = 3.dp).size(19.dp), tint = colors.onBrand)
        }
    }
}

@Composable
private fun SideLabel(
    text: String,
    color: Color,
    modifier: Modifier,
) {
    Text(
        text = text,
        style = AppTheme.typography.bodyMedium,
        color = Color.White,
        modifier = modifier.padding(14.dp).background(color, RoundedCornerShape(9.dp)).padding(12.dp, 6.dp),
    )
}
