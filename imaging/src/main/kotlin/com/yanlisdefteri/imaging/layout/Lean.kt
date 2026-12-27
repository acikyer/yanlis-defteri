// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.layout

import com.yanlisdefteri.imaging.ops.median
import com.yanlisdefteri.imaging.ops.withMats
import com.yanlisdefteri.imaging.text.Blob
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.imgproc.Imgproc
import kotlin.math.floor

// heights of small letters as a share of tall ones, and how many of them a line of words has
private const val SPECK = 0.5
private const val SMALL_LETTER = 0.76
private const val MIXED = 0.3
private const val BINS = 81
private const val MIDDLE = BINS / 2

// bins per glyph height
private const val FINENESS = 30.0
private const val SEARCH = 20
private const val BODY = 0.6
private const val REACH = 0.8
private const val NEIGHBOURS = 5
private const val LEAN = 1.15

// all in glyph heights
private const val LONGEST_STROKE = 1.2
private const val LONGEST_SHAPE = 8.0
private const val TALLEST_SHAPE = 4.0
private const val THIN = 0.18
private const val SHORTEST_RULE = 2.0

/** Ink found just above and just below the bodies of the text lines; [votes] counts lines one way or the other. */
class Lean(
    private val above: Double,
    private val below: Double,
    val votes: Int,
) {
    /** From -1 (all below, upside down) to 1 (all above, upright). */
    val share: Double get() = if (above + below == 0.0) 0.0 else (above - below) / (above + below)
}

private class Ink(
    val pixels: ByteArray,
    val width: Int,
    val height: Int,
) {
    fun at(
        x: Int,
        y: Int,
    ): Boolean = y in 0 until height && pixels[y * width + x].toInt() != 0
}

private fun isRule(
    piece: Blob,
    size: Double,
): Boolean =
    piece.w > LONGEST_SHAPE * size || piece.h > TALLEST_SHAPE * size ||
        (piece.w > SHORTEST_RULE * size && piece.area < THIN * size * piece.w)

/** The ink of [mask] without underlines, ruled lines and table borders. */
private fun letterInk(
    mask: Mat,
    size: Double,
): Ink =
    withMats { m ->
        // flat rules go first, so that the letters standing on one come free of it
        val kernel = m.track(Mat.ones(1, (LONGEST_STROKE * size).toInt() + 1, CvType.CV_8U))
        val flat = m.mat()
        Imgproc.morphologyEx(mask, flat, Imgproc.MORPH_OPEN, kernel)
        val rest = m.mat()
        Core.subtract(mask, flat, rest)
        val labels = m.mat()
        val stats = m.mat()
        val count = Imgproc.connectedComponentsWithStats(rest, labels, stats, m.mat(), 8)
        val table = IntArray(count * 5)
        stats.get(0, 0, table)
        val letter =
            BooleanArray(count) {
                val at = it * 5
                it > 0 && !isRule(Blob(table[at], table[at + 1], table[at + 2], table[at + 3], table[at + 4]), size)
            }
        val label = IntArray(mask.total().toInt())
        labels.get(0, 0, label)
        Ink(ByteArray(label.size) { if (letter[label[it]]) 1 else 0 }, mask.cols(), mask.rows())
    }

/** Adds the columns of one letter to the line's row profile, following the local slope of the line. */
private fun addLetter(
    ink: Ink,
    line: List<Blob>,
    index: Int,
    size: Double,
    profile: IntArray,
) {
    val from = (index - NEIGHBOURS).coerceAtMost(line.size - 2 * NEIGHBOURS - 1).coerceAtLeast(0)
    val near = line.subList(from, minOf(line.size, from + 2 * NEIGHBOURS + 1))
    val meanX = near.sumOf { it.cx } / near.size
    val meanY = near.sumOf { it.cy } / near.size
    val spread = near.sumOf { (it.cx - meanX) * (it.cx - meanX) }
    val slope = if (spread > 0) near.sumOf { (it.cx - meanX) * (it.cy - meanY) } / spread else 0.0
    val letter = line[index]
    val middle = median(DoubleArray(near.size) { near[it].cy - slope * (near[it].cx - letter.cx) })
    var end = letter.x + letter.w
    val next = line.getOrNull(index + 1)
    if (next != null && next.x - end < size) end = maxOf(end, next.x)
    for (x in letter.x until minOf(end, ink.width)) {
        val centre = middle + slope * (x - letter.cx)
        for (bin in 0 until BINS) {
            // floor, not round: blob centres count from pixel edges, and rounding would favour one side
            if (ink.at(x, floor(centre + (bin - MIDDLE) * size / FINENESS).toInt())) profile[bin]++
        }
    }
}

/** Ink above and below the densest band of one line, or null for an empty line. */
private fun outsideBody(
    ink: Ink,
    line: List<Blob>,
): Pair<Int, Int>? {
    val size = median(DoubleArray(line.size) { line[it].h.toDouble() })
    val profile = IntArray(BINS)
    for (index in line.indices) addLetter(ink, line, index, size, profile)
    val central = SEARCH..BINS - 1 - SEARCH
    val dense = central.maxOf { profile[it] }
    if (dense == 0) return null
    val body = central.filter { profile[it] >= BODY * dense }
    val reach = maxOf(6, (REACH * (body.last() - body.first())).toInt())
    val above = (maxOf(0, body.first() - reach) until body.first()).sumOf { profile[it] }
    val below = (body.last() + 1..minOf(BINS - 1, body.last() + reach)).sumOf { profile[it] }
    return above to below
}

/** Whether a line has small letters among tall ones; digits and capitals look the same both ways up. */
private fun mixesHeights(line: List<Blob>): Boolean {
    val heights = line.map { it.h }.sorted()
    val tall = heights[heights.size * 9 / 10]
    return heights.count { it > SPECK * tall && it < SMALL_LETTER * tall } >= MIXED * heights.size
}

/** Capitals, ascenders and dots put far more ink above the small letters of [lines] than descenders put below. */
fun leanOf(
    mask: Mat,
    lines: List<List<Blob>>,
): Lean {
    val heights = lines.flatten().map { it.h.toDouble() }.toDoubleArray()
    if (heights.isEmpty()) return Lean(0.0, 0.0, 0)
    val ink = letterInk(mask, median(heights))
    val sides = lines.filter(::mixesHeights).mapNotNull { outsideBody(ink, it) }
    val up = sides.count { it.first > LEAN * it.second }
    val down = sides.count { it.second > LEAN * it.first }
    return Lean(sides.sumOf { it.first }.toDouble(), sides.sumOf { it.second }.toDouble(), up - down)
}
