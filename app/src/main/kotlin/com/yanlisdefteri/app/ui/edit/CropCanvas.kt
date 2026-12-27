package com.yanlisdefteri.app.ui.edit

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

private const val BACKDROP_ARGB = 0xFF77705F
private val PhotoBackdrop = Color(BACKDROP_ARGB)
private val CanvasPadding = 24.dp
private val HandleReach = 24.dp
private val MinTarget = 48.dp

/** Fotoğrafın tuval içindeki piksel yeri. */
internal data class PhotoArea(
    val origin: Offset,
    val size: Size,
) {
    fun pixels(box: CropBox) =
        CropBox(
            left = origin.x + box.left * size.width,
            top = origin.y + box.top * size.height,
            right = origin.x + box.right * size.width,
            bottom = origin.y + box.bottom * size.height,
        )
}

@Composable
internal fun CropCanvas(
    state: CropUiState.Ready,
    onEvent: (CropEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.background(PhotoBackdrop)) {
        val density = LocalDensity.current
        val canvasWidth = constraints.maxWidth.toFloat()
        val canvasHeight = constraints.maxHeight.toFloat()
        val area = fit(state, constraints.maxWidth, constraints.maxHeight, with(density) { CanvasPadding.toPx() })
        val latest by rememberUpdatedState(state)
        // Alan değişince (ör. hata satırı kalkınca) süren jest iptal olmasın diye anahtar değil.
        val latestArea by rememberUpdatedState(area)
        val events by rememberUpdatedState(onEvent)
        Box(
            Modifier
                .align(Alignment.TopStart)
                .size(maxWidth, maxHeight)
                .systemGestureExclusion()
                .pointerInput(Unit) { frameGestures({ latestArea }, { latest }, { events(it) }) },
        ) {
            with(density) {
                Image(
                    bitmap = state.photo,
                    contentDescription = null,
                    modifier =
                        Modifier
                            .offset(area.origin.x.toDp(), area.origin.y.toDp())
                            .size(area.size.width.toDp(), area.size.height.toDp()),
                    contentScale = ContentScale.FillBounds,
                )
                state.draft.frames.forEachIndexed { index, frame ->
                    key(frame.key) {
                        val box = area.pixels(frame.box)
                        val target =
                            box.reachable(MinTarget.toPx(), canvasWidth, canvasHeight)
                        FrameView(
                            frame = frame,
                            number = index + 1,
                            selected = frame.key == state.draft.selected,
                            onEvent = onEvent,
                            modifier =
                                Modifier
                                    .offset(target.left.toDp(), target.top.toDp())
                                    .size(target.width.toDp(), target.height.toDp()),
                            drawn =
                                Modifier
                                    .offset((box.left - target.left).toDp(), (box.top - target.top).toDp())
                                    .size(box.width.toDp(), box.height.toDp()),
                        )
                    }
                }
            }
        }
    }
}

private fun fit(
    state: CropUiState.Ready,
    width: Int,
    height: Int,
    padding: Float,
): PhotoArea {
    val room = Size((width - 2 * padding).coerceAtLeast(1f), (height - 2 * padding).coerceAtLeast(1f))
    val scale = minOf(room.width / state.photo.width, room.height / state.photo.height)
    val size = Size(state.photo.width * scale, state.photo.height * scale)
    return PhotoArea(Offset((width - size.width) / 2, (height - size.height) / 2), size)
}

private suspend fun PointerInputScope.frameGestures(
    area: () -> PhotoArea,
    state: () -> CropUiState.Ready,
    onEvent: (CropEvent) -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown()
        val limits = TouchLimits(HandleReach.toPx(), MinTarget.toPx(), size.width.toFloat(), size.height.toFloat())
        val draft = state().draft
        val frames = draft.frames.map { it.key to area().pixels(it.box) }
        val grab = grabAt(down.position, frames, draft.selected, limits) ?: return@awaitEachGesture
        down.consume()
        onEvent(CropEvent.Edit { it.select(grab.key) })
        val first = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
        onEvent(CropEvent.Edit { it.startDrag(grab.key) })
        var total = first.position - down.position
        val apply = {
            val size = area().size
            val dx = total.x / size.width
            val dy = total.y / size.height
            onEvent(
                CropEvent.Edit { draft ->
                    draft.drag { box -> grab.corner?.let { box.resized(it, dx, dy) } ?: box.moved(dx, dy) }
                },
            )
        }
        try {
            apply()
            drag(first.id) {
                total += it.positionChange()
                it.consume()
                apply()
            }
        } finally {
            onEvent(CropEvent.Edit(CropDraft::endDrag))
        }
    }
}
