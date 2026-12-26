// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.layout

import com.yanlisdefteri.imaging.ops.median
import com.yanlisdefteri.imaging.text.Blob
import kotlin.math.floor

private const val BINS = 81
private const val MIDDLE = BINS / 2

// bins per glyph height
private const val FINENESS = 30.0
private const val SEARCH = 20
private const val BODY = 0.6
private const val REACH = 0.8
private const val NEIGHBOURS = 5
private const val LEAN = 1.15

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

/**
 * Latin text puts far more ink above the small letters (capitals, ascenders, dots) than below them.
 * [pixels] is an ink mask [width] wide and [height] high, [lines] the text lines found in it.
 */
fun leanOf(
    pixels: ByteArray,
    width: Int,
    height: Int,
    lines: List<List<Blob>>,
): Lean {
    val ink = Ink(pixels, width, height)
    val sides = lines.mapNotNull { outsideBody(ink, it) }
    val up = sides.count { it.first > LEAN * it.second }
    val down = sides.count { it.second > LEAN * it.first }
    return Lean(sides.sumOf { it.first }.toDouble(), sides.sumOf { it.second }.toDouble(), up - down)
}
