// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.text

import com.yanlisdefteri.imaging.ops.median
import com.yanlisdefteri.imaging.solve.polyfit
import com.yanlisdefteri.imaging.solve.polyval
import kotlin.math.abs

/** Points of one text line: glyph centres x with their bottoms and the fitted baseline. */
class Baseline(
    val x: DoubleArray,
    val y: DoubleArray,
    val fitted: DoubleArray,
    val height: Double,
) {
    val span: Double get() = x.max() - x.min()
}

/** Cubic (or lower) fit that sticks to the lowest run of bottoms; returns residuals in glyph heights. */
private fun robustResiduals(
    t: DoubleArray,
    bottoms: DoubleArray,
    height: Double,
): Pair<DoubleArray, DoubleArray>? {
    val degree = minOf(3, 1 + t.size / 12)
    val weights = DoubleArray(t.size) { 1.0 }
    var coefficients = DoubleArray(1)
    val residual = DoubleArray(t.size)
    repeat(25) {
        coefficients = polyfit(t, bottoms, degree, weights) ?: return null
        for (i in t.indices) {
            residual[i] = (bottoms[i] - polyval(coefficients, t[i])) / height
            val limit = if (residual[i] > 0) 0.05 else 0.09
            weights[i] = 1 / (1 + (residual[i] / limit) * (residual[i] / limit))
        }
    }
    return coefficients to residual
}

/** Robust baseline; descenders and fraction parts are left out. */
fun baseline(
    glyphs: List<Blob>,
    line: IntArray,
): Baseline? {
    if (line.size < 4) return null
    val xs = DoubleArray(line.size) { glyphs[line[it]].cx }
    val bottoms = DoubleArray(line.size) { glyphs[line[it]].bottom }
    val height = median(DoubleArray(line.size) { glyphs[line[it]].h.toDouble() })
    val mid = median(xs)
    val spread = maxOf(xs.max() - xs.min(), 1.0)
    val t = DoubleArray(xs.size) { (xs[it] - mid) / spread }
    val fitted = robustResiduals(t, bottoms, height)
    val keep = fitted?.let { (_, residual) -> t.indices.filter { abs(residual[it]) < 0.12 } }.orEmpty()
    return fitted?.takeIf { keep.size >= 5 }?.let { (coefficients, _) ->
        Baseline(
            DoubleArray(keep.size) { xs[keep[it]] },
            DoubleArray(keep.size) { bottoms[keep[it]] },
            DoubleArray(keep.size) { polyval(coefficients, t[keep[it]]) },
            height,
        )
    }
}

/** Joins chains that continue each other across word gaps. */
fun mergeLines(
    glyphs: List<Blob>,
    lines: List<IntArray>,
    height: Double,
): List<IntArray> {
    class Part(
        val left: Double,
        val right: Double,
        val bottom: Double,
        val size: Double,
        val line: IntArray,
    )
    val parts =
        lines
            .map { line ->
                Part(
                    line.minOf { glyphs[it].x }.toDouble(),
                    line.maxOf { glyphs[it].x + glyphs[it].w }.toDouble(),
                    median(DoubleArray(line.size) { glyphs[line[it]].bottom }),
                    median(DoubleArray(line.size) { glyphs[line[it]].h.toDouble() }),
                    line,
                )
            }.sortedBy { it.left }
    val groups = ArrayList<MutableList<Part>>()
    for (part in parts) {
        val group =
            groups.firstOrNull {
                val last = it.last()
                part.left > last.right - height && part.left - last.right < 8 * height &&
                    abs(part.bottom - last.bottom) < 0.35 * height && part.size / last.size in 0.75..1.33
            }
        if (group != null) group.add(part) else groups.add(mutableListOf(part))
    }
    return groups.map { group -> group.flatMap { it.line.asList() }.toIntArray() }
}
