// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.layout

import com.yanlisdefteri.imaging.ops.median
import com.yanlisdefteri.imaging.ops.resized
import com.yanlisdefteri.imaging.ops.rotateQuarter
import com.yanlisdefteri.imaging.ops.toGray
import com.yanlisdefteri.imaging.ops.withMats
import com.yanlisdefteri.imaging.text.Blob
import com.yanlisdefteri.imaging.text.LineLinker
import com.yanlisdefteri.imaging.text.blobs
import com.yanlisdefteri.imaging.text.glyphs
import com.yanlisdefteri.imaging.text.inkMask
import com.yanlisdefteri.imaging.text.textScale
import org.opencv.core.Mat
import org.opencv.core.Rect
import kotlin.math.abs

// print taken from afar needs every pixel, so only larger than usual photos are shrunk
private const val WORKING_SIDE = 4000.0
private const val MIN_LINE = 6
private const val MIN_VOTES = 2
private const val MIN_SHARE = 0.05
private const val CLEAR_AXIS = 3
private const val RAGGED = 2.0
private const val MIN_ROWS = 5
private const val EDGE = 1

/** The text lines of one quarter turn of the ink mask. */
private class Reading(
    val mask: Mat,
    val lines: List<List<Blob>>,
) {
    val letters: Int = lines.sumOf { it.size }
}

private fun read(mask: Mat): Reading {
    val letters = glyphs(blobs(mask))
    val lines = LineLinker(letters).link(minLength = MIN_LINE).map { line -> line.map { letters[it] } }
    return Reading(mask, lines)
}

/** Typical jump of a line end from one line to the next. */
private fun jitter(edges: List<Int>): Double = median(DoubleArray(edges.size - 1) { abs(edges[it + 1] - edges[it]).toDouble() })

/** Pieces of one printed row, parted by wide gaps, put back together; top row first. */
private fun rowsOf(lines: List<List<Blob>>): List<List<Blob>> {
    val rows = ArrayList<MutableList<Blob>>()
    var last = 0.0
    for (line in lines.sortedBy { line -> line.sumOf { it.cy } / line.size }) {
        val middle = line.sumOf { it.cy } / line.size
        if (rows.isNotEmpty() && middle - last < line.sumOf { it.h } / (2.0 * line.size)) {
            rows.last().addAll(line)
        } else {
            rows.add(line.toMutableList())
        }
        last = middle
    }
    return rows
}

/** Print is set flush left: true or false when one side of [lines] is clearly the even one, else null. */
private fun flushLeft(
    lines: List<List<Blob>>,
    width: Int,
): Boolean? {
    val rows = rowsOf(lines)
    if (rows.size < MIN_ROWS) return null
    val starts = rows.map { row -> row.minOf { it.x } }
    val ends = rows.map { row -> row.maxOf { it.x + it.w } }
    // lines cut off by the frame look even without being set that way
    val cut = starts.count { it <= EDGE } + ends.count { it >= width - EDGE }
    return when {
        cut > rows.size / 2 -> null
        jitter(ends) > RAGGED * jitter(starts) -> true
        jitter(starts) > RAGGED * jitter(ends) -> false
        else -> null
    }
}

/** The turn for lines clearly on their side when the letters cannot tell up from down; 0 without a margin to go by. */
private fun sideways(
    lines: List<List<Blob>>,
    width: Int,
): Int =
    when (flushLeft(lines, width)) {
        true -> 1
        false -> 3
        null -> 0
    }

/** Clockwise quarter turns that make the text upright; when in doubt, only sideways text is turned. */
fun quarterTurnsOf(bgr: Mat): Int =
    withMats { m ->
        val gray = m.track(toGray(bgr))
        val scale = minOf(textScale(gray), WORKING_SIDE / maxOf(gray.cols(), gray.rows()))
        val small = m.track(resized(gray, scale))
        val w = small.cols()
        val h = small.rows()
        if (w < 64 || h < 64) return@withMats 0
        val center = m.track(small.submat(Rect(w / 8, h / 8, w * 3 / 4, h * 3 / 4)))
        val mask = m.track(inkMask(center))
        val level = read(mask)
        val upended = read(m.track(rotateQuarter(mask, 1)))
        turnsOf(level, upended)
    }

private fun turnsOf(
    level: Reading,
    upended: Reading,
): Int {
    val axis = if (level.letters >= upended.letters) 0 else 1
    val best = if (axis == 0) level else upended
    val lean = leanOf(best.mask, best.lines)
    return when {
        lean.votes >= MIN_VOTES && lean.share >= MIN_SHARE -> axis

        lean.votes <= -MIN_VOTES && lean.share <= -MIN_SHARE -> axis + 2

        // lines this clearly on their side get turned even when the letters cannot tell up from down
        axis == 1 && upended.letters >= CLEAR_AXIS * maxOf(level.letters, MIN_LINE) -> sideways(best.lines, best.mask.cols())

        else -> 0
    }
}
