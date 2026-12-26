// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.layout

import com.yanlisdefteri.imaging.text.Blob
import org.opencv.core.Rect
import kotlin.math.abs

private const val MARGIN = 0.8

private fun insideShare(
    blob: Blob,
    rect: Rect,
): Double {
    val w = minOf(blob.x + blob.w, rect.x + rect.width) - maxOf(blob.x, rect.x)
    val h = minOf(blob.y + blob.h, rect.y + rect.height) - maxOf(blob.y, rect.y)
    return if (w <= 0 || h <= 0) 0.0 else w.toDouble() * h / (blob.w * blob.h)
}

/** A line belongs to the box when its middle row is inside and enough of it, or of the box, overlaps. */
private fun belongs(
    line: List<Blob>,
    rect: Rect,
): Boolean {
    val middle = line.map { it.cy }.sorted()[line.size / 2]
    if (middle < rect.y || middle > rect.y + rect.height) return false
    val left = line.minOf { it.x }
    val right = line.maxOf { it.x + it.w }
    val overlap = minOf(right, rect.x + rect.width) - maxOf(left, rect.x)
    return overlap > 0.3 * (right - left) || overlap > 0.5 * rect.width
}

private class Edges(
    var left: Int,
    var top: Int,
    var right: Int,
    var bottom: Int,
) {
    /** Pulls the margin back so that it stops before a neighbouring mark. */
    fun include(mark: Blob) {
        left = minOf(left, mark.x)
        top = minOf(top, mark.y)
        right = maxOf(right, mark.x + mark.w)
        bottom = maxOf(bottom, mark.y + mark.h)
    }

    fun surrounds(
        mark: Blob,
        reach: Int,
    ): Boolean {
        val across = mark.x >= left - reach && mark.x + mark.w <= right + reach
        return across && mark.y >= top - reach && mark.y + mark.h <= bottom + reach
    }

    fun avoid(
        box: Edges,
        other: Blob,
    ) {
        val sideways = other.x < box.right && other.x + other.w > box.left
        val level = other.y < box.bottom && other.y + other.h > box.top
        if (sideways && other.y + other.h <= box.top) top = maxOf(top, other.y + other.h + 1)
        if (sideways && other.y >= box.bottom) bottom = minOf(bottom, other.y - 1)
        if (level && other.x + other.w <= box.left) left = maxOf(left, other.x + other.w + 1)
        if (level && other.x >= box.right) right = minOf(right, other.x - 1)
    }
}

/** Marks of the lines that belong to [approx], plus loose marks mostly inside it. */
private fun owned(
    content: Content,
    approx: Rect,
): Pair<Set<Blob>, Set<Blob>> {
    val kept = HashSet<Blob>()
    val foreign = HashSet<Blob>()
    for (line in content.lines) (if (belongs(line, approx)) kept else foreign).addAll(line)
    kept.addAll(content.marks.filter { it !in foreign && insideShare(it, approx) >= 0.5 })
    return kept to foreign
}

/** Walks letter by letter from a line end (direction +1 right, -1 left), so tilted rows stay local. */
private fun walk(
    content: Content,
    kept: MutableSet<Blob>,
    end: Blob,
    direction: Int,
) {
    val height = content.textHeight
    var current = end
    while (true) {
        val next =
            content.marks
                .filter {
                    val gap = if (direction > 0) it.x - (current.x + current.w) else current.x - (it.x + it.w)
                    val ahead = (it.cx - current.cx) * direction > 0
                    ahead && gap <= 1.5 * height && abs(it.cy - current.cy) < 0.8 * height &&
                        it.h <= 2.2 * height && it.w <= 6 * height
                }.onEach { kept.add(it) }
                .filter { it.h >= 0.5 * height }
                .minByOrNull { (it.cx - current.cx) * direction }
                ?: return
        current = next
    }
}

/** Follows each owned line sideways across word gaps, so a short rough box cannot cut its end off. */
private fun completeRows(
    content: Content,
    kept: MutableSet<Blob>,
) {
    for (line in content.lines.filter { line -> line.any { it in kept } }) {
        walk(content, kept, line.maxBy { it.x + it.w }, 1)
        walk(content, kept, line.minBy { it.x }, -1)
    }
}

/** Tightest box around the marks that belong to [approx], with a small margin; null when it is empty. */
fun snap(
    content: Content,
    approx: Rect,
    width: Int,
    height: Int,
): Rect? {
    val kept = HashSet(owned(content, approx).first)
    if (kept.isEmpty()) return null
    completeRows(content, kept)
    val box = Edges(kept.minOf { it.x }, kept.minOf { it.y }, kept.maxOf { it.x + it.w }, kept.maxOf { it.y + it.h })
    // dots and accents sit outside their line's glyph boxes, so pick up marks touching the box
    val near = (0.5 * content.textHeight).toInt()
    for (mark in content.marks) {
        val small = mark.h < content.textHeight && mark.w < content.textHeight
        if (small && box.surrounds(mark, near)) {
            kept.add(mark)
            box.include(mark)
        }
    }
    val pad = (MARGIN * content.textHeight).toInt()
    val out = Edges(box.left - pad, box.top - pad, box.right + pad, box.bottom + pad)
    for (mark in content.marks) if (mark !in kept && mark.area > 20) out.avoid(box, mark)
    val left = maxOf(0, out.left)
    val top = maxOf(0, out.top)
    return Rect(left, top, minOf(width, out.right) - left, minOf(height, out.bottom) - top)
}
