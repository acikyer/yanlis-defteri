package com.yanlisdefteri.app.ui.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.theme.AppTheme

private const val STEP = 0.03f
private const val IDLE_FRAME_ARGB = 0xFF6A7296
private val IdleFrame = Color(IDLE_FRAME_ARGB)
private val HandleSize = 20.dp

@Composable
internal fun FrameView(
    frame: DraftFrame,
    number: Int,
    selected: Boolean,
    onEvent: (CropEvent) -> Unit,
    modifier: Modifier = Modifier,
    drawn: Modifier = Modifier,
) {
    val brand = AppTheme.colors.brand
    val color = if (selected) brand else IdleFrame
    val label = stringResource(R.string.edit_frame, number)
    val actions = frameActions(frame.key, onEvent)
    Box(
        modifier
            .semantics {
                contentDescription = label
                this.selected = selected
                role = Role.Button
                customActions = actions
                onClick {
                    onEvent(CropEvent.Edit { it.select(frame.key) })
                    true
                }
            }.onKeyEvent { handleKey(it, frame.key, onEvent) }
            .focusable(),
    ) {
        // Dokunma alanı küçük çerçevede büyür; çizim gerçek yerinde kalır.
        Box(drawn) {
            // Ayrı kutu: kenarlık tutamakların ve numaranın üstüne çizilmesin.
            val fill = if (selected) brand.copy(alpha = 0.08f) else Color.Transparent
            Box(Modifier.matchParentSize().background(fill).border(3.dp, color))
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .sizeIn(minWidth = 30.dp, minHeight = 30.dp)
                    .background(color, RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                    .clearAndSetSemantics {},
                contentAlignment = Alignment.Center,
            ) {
                Text("$number", style = AppTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
            if (selected) Handles()
        }
    }
}

@Composable
private fun BoxScope.Handles() {
    val half = HandleSize / 2
    listOf(
        Triple(Alignment.TopStart, -half, -half),
        Triple(Alignment.TopEnd, half, -half),
        Triple(Alignment.BottomStart, -half, half),
        Triple(Alignment.BottomEnd, half, half),
    ).forEach { (alignment, x, y) ->
        Box(
            Modifier
                .align(alignment)
                .offset(x, y)
                .size(HandleSize)
                .background(Color.White, CircleShape)
                .border(3.5.dp, AppTheme.colors.brand, CircleShape),
        )
    }
}

@Composable
private fun frameActions(
    key: Int,
    onEvent: (CropEvent) -> Unit,
): List<CustomAccessibilityAction> {
    val changes: List<Pair<Int, (CropBox) -> CropBox>> =
        listOf(
            R.string.edit_action_grow to { it.grown(STEP) },
            R.string.edit_action_shrink to { it.grown(-STEP) },
            R.string.edit_action_wider to { it.grown(STEP, 0f) },
            R.string.edit_action_narrower to { it.grown(-STEP, 0f) },
            R.string.edit_action_taller to { it.grown(0f, STEP) },
            R.string.edit_action_shorter to { it.grown(0f, -STEP) },
            R.string.edit_action_left to { it.moved(-STEP, 0f) },
            R.string.edit_action_right to { it.moved(STEP, 0f) },
            R.string.edit_action_up to { it.moved(0f, -STEP) },
            R.string.edit_action_down to { it.moved(0f, STEP) },
        )
    return changes.map { (label, change) ->
        CustomAccessibilityAction(stringResource(label)) {
            onEvent(CropEvent.Edit { it.change(key, change) })
            true
        }
    }
}

/** Ok tuşları taşır, Shift ile sağ alt köşeyi oynatır, Enter seçer. */
private fun handleKey(
    event: KeyEvent,
    key: Int,
    onEvent: (CropEvent) -> Unit,
): Boolean {
    val resize = event.isShiftPressed
    val change: ((CropDraft) -> CropDraft)? =
        when (event.key) {
            Key.Enter, Key.DirectionCenter -> { draft -> draft.select(key) }
            else -> arrowStep(event.key)?.let { (dx, dy) -> { draft -> draft.nudge(key, dx, dy, resize) } }
        }
    if (change != null && event.type == KeyEventType.KeyDown) onEvent(CropEvent.Edit(change))
    return change != null
}

private fun arrowStep(key: Key): Pair<Float, Float>? =
    when (key) {
        Key.DirectionLeft -> -STEP to 0f
        Key.DirectionRight -> STEP to 0f
        Key.DirectionUp -> 0f to -STEP
        Key.DirectionDown -> 0f to STEP
        else -> null
    }

private fun CropDraft.nudge(
    key: Int,
    dx: Float,
    dy: Float,
    resize: Boolean,
) = change(key) { if (resize) it.resized(Corner.BOTTOM_RIGHT, dx, dy) else it.moved(dx, dy) }
