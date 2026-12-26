package com.yanlisdefteri.app.review

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

internal const val CARD_TAG = "review-card"
private const val SWIPE_FRACTION = 0.33f
private const val TILT = 1.2f
private const val SWIPE_TILT = 6f

private class SwipeOffset(
    private val scope: CoroutineScope,
) {
    var value by mutableFloatStateOf(0f)
        private set
    private var settling: Job? = null

    // Süren geri dönüş yeni sürüklemenin konumunu ezmesin.
    fun grab() {
        settling?.cancel()
    }

    fun drag(delta: Float) {
        value += delta
    }

    fun release() {
        settling = scope.launch { animate(value, 0f) { current, _ -> value = current } }
    }
}

private fun Modifier.swipeToMark(
    offset: SwipeOffset,
    width: () -> Int,
    saving: () -> Boolean,
    onSwiped: (solved: Boolean) -> Unit,
): Modifier =
    pointerInput(offset) {
        detectHorizontalDragGestures(
            onDragStart = { offset.grab() },
            onDragEnd = {
                if (width() > 0 && abs(offset.value) >= width() * SWIPE_FRACTION) onSwiped(offset.value > 0)
                offset.release()
            },
            // Sistem dokunuşu keserse kart yalnız yerine döner.
            onDragCancel = { offset.release() },
            onHorizontalDrag = { _, delta -> if (!saving()) offset.drag(delta) },
        )
    }

@Composable
internal fun SwipeCard(
    state: ReviewUiState.Card,
    actions: ReviewActions,
) {
    val scope = rememberCoroutineScope()
    val offset = remember { SwipeOffset(scope) }
    var width by remember { mutableIntStateOf(0) }
    val saving by rememberUpdatedState(state.saving)
    val onSwiped by rememberUpdatedState { solved: Boolean -> actions.onMark(state.card.questionId, solved) }
    val tilt = if (state.showBack) TILT else -TILT
    Box(
        Modifier
            .fillMaxSize()
            .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 30.dp)
            .testTag(CARD_TAG)
            .onSizeChanged { width = it.width }
            .swipeToMark(offset, { width }, { saving }) { onSwiped(it) },
    ) {
        val moving =
            Modifier.fillMaxSize().graphicsLayer {
                translationX = offset.value
                rotationZ = tilt + if (width > 0) offset.value / width * SWIPE_TILT else 0f
            }
        if (state.showBack) {
            CardBack(state.card, { actions.onTurn(false) }, moving)
        } else {
            CardFront(state.card, state.today, { actions.onTurn(true) }, moving)
        }
    }
}
