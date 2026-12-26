// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.page

import com.yanlisdefteri.imaging.ops.median
import com.yanlisdefteri.imaging.ops.quantile
import com.yanlisdefteri.imaging.text.Blob
import org.opencv.core.Rect
import kotlin.math.tan

/** Dominant shear of vertical strokes around (x, y); [confidence] is used as a weight. */
class Slant(
    val x: Double,
    val y: Double,
    val shear: Double,
    val confidence: Double,
)

private const val PAPER_QUANTILE = 0.8
private const val INK_SHARE = 0.84

private val SHEARS = DoubleArray(97) { tan(Math.toRadians(-24 + it * 0.5)) }

/** Dark pixels of a chunk, stored row by row. */
private class Ink(
    val x: IntArray,
    val value: DoubleArray,
    val ends: IntArray,
    val dy: DoubleArray,
    val width: Int,
)

private class GrayPage(
    val pixels: ByteArray,
    val width: Int,
    val height: Int,
)

private fun paperOf(
    page: GrayPage,
    area: Rect,
): Double {
    val counts = IntArray(256)
    for (row in 0 until area.height) {
        val start = (area.y + row) * page.width + area.x
        for (x in 0 until area.width) counts[page.pixels[start + x].toInt() and 0xff]++
    }
    var seen = 0
    val paper =
        counts.indices.first {
            seen += counts[it]
            seen >= PAPER_QUANTILE * area.width * area.height
        }
    return paper.toDouble()
}

private fun ink(
    page: GrayPage,
    area: Rect,
): Ink {
    val gray = page.pixels
    val xs = IntArray(area.width * area.height)
    val values = DoubleArray(xs.size)
    val ends = IntArray(area.height)
    val dys = DoubleArray(area.height)
    var n = 0
    val middle = area.y + area.height / 2.0
    // ink is judged against this chunk's own paper, or shaded paper counts as ink and its upright edges win
    val floor = paperOf(page, area) * INK_SHARE
    for (row in 0 until area.height) {
        val start = (area.y + row) * page.width + area.x
        for (x in 0 until area.width) {
            val v = floor - (gray[start + x].toInt() and 0xff)
            if (v > 0) {
                xs[n] = x
                values[n++] = v
            }
        }
        ends[row] = n
        dys[row] = area.y + row - middle
    }
    return Ink(xs.copyOf(n), values.copyOf(n), ends, dys, area.width)
}

private fun sharpness(
    ink: Ink,
    shear: Double,
): Double {
    val margin = 40
    val bins = DoubleArray(2 * (ink.width + 2 * margin))
    var i = 0
    for (row in ink.ends.indices) {
        // one shift per row: whole pixels move two half bins, so the split between them stays the same
        val pos = (2 * (shear * ink.dy[row] + margin)).coerceIn(0.0, 4.0 * margin)
        val first = pos.toInt()
        val upper = pos - first
        while (i < ink.ends[row]) {
            val k = first + 2 * ink.x[i]
            bins[k] += ink.value[i] * (1 - upper)
            bins[k + 1] += ink.value[i] * upper
            i++
        }
    }
    var sum = 0.0
    var previous = 0.0
    for (at in 2 until bins.size - 2) {
        // no response at half a pixel, or unsheared rows look sharper than they are and upright always wins
        val smooth = (bins[at - 2] + 2 * (bins[at - 1] + bins[at] + bins[at + 1]) + bins[at + 2]) / 8
        sum += (smooth - previous) * (smooth - previous)
        previous = smooth
    }
    return sum
}

private fun slantOf(ink: Ink): Pair<Double, Double>? = if (ink.x.size < 200) null else strongestShear(ink)

private fun strongestShear(ink: Ink): Pair<Double, Double>? {
    val energy = DoubleArray(SHEARS.size)
    for (i in SHEARS.indices step 4) energy[i] = sharpness(ink, SHEARS[i])
    val coarse = (SHEARS.indices step 4).maxBy { energy[it] }
    var best = coarse
    for (i in maxOf(0, coarse - 3)..minOf(SHEARS.size - 1, coarse + 3)) {
        if (energy[i] == 0.0) energy[i] = sharpness(ink, SHEARS[i])
        if (energy[i] > energy[best]) best = i
    }
    val typical = median((SHEARS.indices step 4).map { energy[it] }.toDoubleArray())
    val confidence = energy[best] / maxOf(typical, 1.0)
    val inside = best > 0 && best < SHEARS.size - 1
    return if (inside && confidence > 1.05) SHEARS[best] to minOf(confidence - 1, 1.5) else null
}

/** Text chunk of one line, padded to take in the whole strokes. */
private fun chunkArea(
    part: List<Blob>,
    page: GrayPage,
): Rect? {
    val left = maxOf(0, part.minOf { it.x } - 6)
    val right = minOf(page.width, part.maxOf { it.x + it.w } + 6)
    val top = maxOf(0, quantile(DoubleArray(part.size) { part[it].y.toDouble() }, 0.5).toInt() - 8)
    val bottom = minOf(page.height, median(DoubleArray(part.size) { part[it].bottom }).toInt() + 2)
    val area = Rect(left, top, right - left, bottom - top)
    return area.takeIf { it.width > 0 && it.height > 0 && it.width * it.height >= 500 }
}

/** Vertical stroke directions of a flattened gray page. */
fun slants(
    pixels: ByteArray,
    width: Int,
    glyphs: List<Blob>,
    lines: List<IntArray>,
): List<Slant> {
    val page = GrayPage(pixels, width, pixels.size / width)
    val parts =
        lines.flatMap { line ->
            (0 until maxOf(1, line.size - 13) step 7).map { start ->
                (start until minOf(line.size, start + 16)).map { glyphs[line[it]] }
            }
        }
    return parts.filter { it.size >= 10 }.mapNotNull { part ->
        val area = chunkArea(part, page) ?: return@mapNotNull null
        slantOf(ink(page, area))?.let { (shear, confidence) ->
            Slant(area.x + area.width / 2.0, area.y + area.height / 2.0, shear, confidence)
        }
    }
}
