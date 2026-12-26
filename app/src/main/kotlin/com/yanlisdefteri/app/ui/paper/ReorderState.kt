package com.yanlisdefteri.app.ui.paper

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Rect
import kotlin.math.abs

private const val SCROLL_PER_FRAME = 14f

internal data class RowPosition(
    val index: Int,
    val count: Int,
)

/** Sürüklenen satırın konumu; sıra yalnız parmak kalkınca değişir. */
@Stable
internal class ReorderState(
    val scroll: ScrollState,
) {
    var dragged by mutableStateOf<Int?>(null)
        private set
    var offset by mutableFloatStateOf(0f)
        private set
    var edge by mutableIntStateOf(0)
        private set
    var viewport = Rect.Zero
    var edgeSize = 0f
    private val heights = mutableStateMapOf<Int, Int>()

    fun measured(
        index: Int,
        height: Int,
    ) {
        heights[index] = height
    }

    fun start(index: Int) {
        dragged = index
        offset = 0f
    }

    fun drag(
        delta: Float,
        fingerY: Float,
    ) {
        offset += delta
        edge =
            when {
                fingerY > viewport.bottom - edgeSize -> 1
                fingerY < viewport.top + edgeSize -> -1
                else -> 0
            }
    }

    fun scrolled(distance: Float) {
        offset += distance
    }

    fun stop() {
        dragged = null
        offset = 0f
        edge = 0
    }

    /** Sürüklenen satırın bırakılırsa gideceği sıra. */
    fun target(count: Int): Int {
        val from = dragged ?: return 0
        val step = if (offset > 0) 1 else -1
        var index = from
        var remaining = abs(offset)
        var next = heights[index + step]
        while (index + step in 0 until count && next != null && remaining > next / 2f) {
            remaining -= next
            index += step
            next = heights[index + step]
        }
        return index
    }

    fun translation(
        index: Int,
        count: Int,
    ): Float {
        val from = dragged
        val target = target(count)
        val height = (from?.let(heights::get) ?: 0).toFloat()
        return when {
            from == null -> 0f
            index == from -> offset
            index in (from + 1)..target -> -height
            index in target until from -> height
            else -> 0f
        }
    }
}

@Composable
internal fun rememberReorderState(scroll: ScrollState): ReorderState {
    val state = remember(scroll) { ReorderState(scroll) }
    LaunchedEffect(state.edge) {
        while (state.edge != 0) {
            withFrameNanos { }
            val moved = scroll.scrollBy(state.edge * SCROLL_PER_FRAME)
            if (moved == 0f) break
            state.scrolled(moved)
        }
    }
    return state
}
