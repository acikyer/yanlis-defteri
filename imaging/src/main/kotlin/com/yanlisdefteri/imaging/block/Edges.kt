// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.block

import com.yanlisdefteri.imaging.text.Blob
import org.opencv.core.Rect

/** Where the question is, and the pieces of printed rules inside that rectangle. */
class Found(
    val box: Rect,
    val rules: List<Rect>,
    val kept: List<Rect>,
)

internal class Box(
    var left: Int,
    var top: Int,
    var right: Int,
    var bottom: Int,
) {
    fun add(mark: Blob) {
        left = minOf(left, mark.x)
        top = minOf(top, mark.y)
        right = maxOf(right, mark.x + mark.w)
        bottom = maxOf(bottom, mark.y + mark.h)
    }

    fun gapTo(mark: Blob): Int = maxOf(left - (mark.x + mark.w), mark.x - right, top - (mark.y + mark.h), mark.y - bottom, 0)

    fun holds(mark: Blob): Boolean = mark.x >= left && mark.y >= top && mark.x + mark.w <= right && mark.y + mark.h <= bottom
}

internal fun boxOf(items: List<Blob>): Box {
    val first = items.first()
    val box = Box(first.x, first.y, first.x + first.w, first.y + first.h)
    items.forEach { box.add(it) }
    return box
}

/** Takes in dots, commas, hyphens, accents and pen strokes that sit right next to the block. */
internal fun absorb(
    sheet: Sheet,
    box: Box,
    loose: List<Blob>,
): List<Blob> {
    val reach = 0.6 * sheet.em
    repeat(4) {
        for (mark in loose) if (!box.holds(mark) && box.gapTo(mark) <= reach) box.add(mark)
    }
    return loose.filter { box.holds(it) }
}

/** The margin edges pulled back from one foreign mark beside [box]. */
private fun clip(
    out: Box,
    box: Box,
    mark: Blob,
) {
    val level = mark.y < box.bottom && mark.y + mark.h > box.top
    val upright = mark.x < box.right && mark.x + mark.w > box.left
    if (level && mark.x + mark.w <= box.left) out.left = maxOf(out.left, mark.x + mark.w + 1)
    if (level && mark.x >= box.right) out.right = minOf(out.right, mark.x - 1)
    if (upright && mark.y + mark.h <= box.top) out.top = maxOf(out.top, mark.y + mark.h + 1)
    if (upright && mark.y >= box.bottom) out.bottom = minOf(out.bottom, mark.y - 1)
}

/** A small margin that stops short of anything foreign next to the block. */
internal fun padded(
    sheet: Sheet,
    box: Box,
): Rect {
    val pad = (0.25 * sheet.em).toInt()
    val out = Box(box.left - pad, box.top - pad, box.right + pad, box.bottom + pad)
    sheet.marks.filter { it.area > 12 && box.gapTo(it) in 1..pad }.forEach { clip(out, box, it) }
    val left = out.left.coerceIn(0, sheet.width - 1)
    val top = out.top.coerceIn(0, sheet.height - 1)
    return Rect(left, top, (out.right - left).coerceIn(1, sheet.width - left), (out.bottom - top).coerceIn(1, sheet.height - top))
}
