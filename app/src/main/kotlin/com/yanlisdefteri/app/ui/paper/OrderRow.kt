package com.yanlisdefteri.app.ui.paper

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.AppIconButton
import com.yanlisdefteri.app.ui.components.bottomLine
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme

private val ONE_LINE_WIDTH = 330.dp
private val FIXED_PARTS_WIDTH = 190.dp
private val SCALED_PARTS_WIDTH = 65.dp

@Composable
internal fun OrderRow(
    item: A4Item,
    position: RowPosition,
    reorder: ReorderState,
    actions: A4Actions,
) {
    val (index, count) = position
    val dragged = reorder.dragged == index
    val frame =
        Modifier
            .zIndex(if (dragged) 1f else 0f)
            .graphicsLayer { translationY = reorder.translation(index, count) }
            .onSizeChanged { reorder.measured(index, it.height) }
            .fillMaxWidth()
            .background(if (dragged) AppTheme.colors.tint else AppTheme.colors.background)
            .bottomLine(AppTheme.colors.line)
            .heightIn(min = 72.dp)
            .padding(vertical = 8.dp)
    BoxWithConstraints(frame, contentAlignment = Alignment.CenterStart) {
        // Büyük yazıda ve dar ekranda ad kendi satırını alır; düğmeler altına iner.
        if (!fitsOneLine(item.name, maxWidth)) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NumberAndThumbnail(item, index)
                    Name(item, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), Arrangement.End, Alignment.CenterVertically) {
                    RowControls(item, position, reorder, actions)
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NumberAndThumbnail(item, index)
                Name(item, Modifier.weight(1f).padding(horizontal = 8.dp))
                RowControls(item, position, reorder, actions)
            }
        }
    }
}

/** Konu adı kelime ortasından bölünecekse satır yetmiyor demektir. */
@Composable
private fun fitsOneLine(
    name: String,
    width: Dp,
): Boolean {
    val density = LocalDensity.current
    if (width < ONE_LINE_WIDTH * density.fontScale) return false
    val measurer = rememberTextMeasurer()
    val style = LocalTextStyle.current.merge(fontWeight = FontWeight.Medium)
    val longestWord = remember(name, style, density) { name.split(' ').maxOf { measurer.measure(it, style).size.width } }
    val left = width - FIXED_PARTS_WIDTH - SCALED_PARTS_WIDTH * density.fontScale
    return with(density) { longestWord.toDp() } <= left
}

@Composable
private fun NumberAndThumbnail(
    item: A4Item,
    index: Int,
) {
    Text(
        text = (index + 1).toString(),
        modifier = Modifier.widthIn(min = 20.dp).padding(end = 4.dp),
        fontWeight = FontWeight.SemiBold,
        color = AppTheme.colors.ink,
    )
    Thumbnail(item.question.image)
}

@Composable
private fun Name(
    item: A4Item,
    modifier: Modifier,
) {
    Text(item.name, modifier, fontWeight = FontWeight.Medium, color = AppTheme.colors.ink)
}

@Composable
private fun RowControls(
    item: A4Item,
    position: RowPosition,
    reorder: ReorderState,
    actions: A4Actions,
) {
    ScaleButton(item) { actions.onCycleSize(item.id) }
    DragHandle(item, position, reorder, actions.onMove)
    AppIconButton(
        icon = AppIcons.Close,
        contentDescription = stringResource(R.string.paper_remove, item.spokenName),
        onClick = { actions.onRemove(item.id) },
        tint = AppTheme.colors.muted,
    )
}

@Composable
private fun ScaleButton(
    item: A4Item,
    onClick: () -> Unit,
) {
    val size = item.size.displayName
    val description = stringResource(R.string.paper_change_scale, item.spokenName)
    TextButton(
        onClick = onClick,
        modifier =
            Modifier
                .heightIn(min = 48.dp)
                .semantics {
                    contentDescription = description
                    stateDescription = size
                },
        shape = RoundedCornerShape(11.dp),
        contentPadding = PaddingValues(horizontal = 8.dp),
        colors = tonalTextButtonColors(),
    ) {
        Text(size, style = AppTheme.typography.bodyMedium)
    }
}

@Composable
private fun DragHandle(
    item: A4Item,
    position: RowPosition,
    reorder: ReorderState,
    onMove: (Int, Int) -> Unit,
) {
    val current by rememberUpdatedState(position)
    val move by rememberUpdatedState(onMove)
    val description = stringResource(R.string.paper_drag, item.spokenName)
    val up = stringResource(R.string.paper_move_up)
    val down = stringResource(R.string.paper_move_down)
    // pointerInput ilk kompozisyondaki nesneyi tutar; konum her zaman aynı kutuya yazılmalı.
    val handle = remember { HandlePosition() }
    Box(
        modifier =
            Modifier
                .size(48.dp)
                .onGloballyPositioned { handle.coordinates = it }
                .semantics(mergeDescendants = true) {
                    contentDescription = description
                    customActions =
                        buildList {
                            val (index, count) = position
                            if (index > 0) add(moveAction(up) { onMove(index, index - 1) })
                            if (index < count - 1) add(moveAction(down) { onMove(index, index + 1) })
                        }
                }.pointerInput(item.id) {
                    detectVerticalDragGestures(
                        onDragStart = { reorder.start(current.index) },
                        onDragEnd = {
                            val from = current.index
                            val to = reorder.target(current.count)
                            reorder.stop()
                            if (from != to) move(from, to)
                        },
                        onDragCancel = { reorder.stop() },
                    ) { change, delta ->
                        change.consume()
                        reorder.drag(delta, handle.coordinates?.localToWindow(change.position)?.y ?: 0f)
                    }
                },
        contentAlignment = Alignment.Center,
    ) {
        Icon(AppIcons.DragHandle, contentDescription = null, modifier = Modifier.size(24.dp), tint = AppTheme.colors.muted)
    }
}

private class HandlePosition {
    var coordinates: LayoutCoordinates? = null
}

private fun moveAction(
    label: String,
    move: () -> Unit,
) = CustomAccessibilityAction(label) {
    move()
    true
}
