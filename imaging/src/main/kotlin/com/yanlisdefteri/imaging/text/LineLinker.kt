// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.text

import com.yanlisdefteri.imaging.ops.median
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.tan

/** Links every glyph to its right neighbour and returns chains of glyph indices (text lines). */
class LineLinker(
    private val glyphs: List<Blob>,
) {
    private val order = glyphs.indices.sortedBy { glyphs[it].x }.toIntArray()
    private val xs = IntArray(order.size) { glyphs[order[it]].x }

    fun link(
        angleDeg: Double = 0.0,
        minLength: Int = 7,
    ): List<IntArray> {
        val slopes = DoubleArray(glyphs.size) { tan(Math.toRadians(angleDeg)) }
        var lines = emptyList<IntArray>()
        for (tolerance in doubleArrayOf(0.55, 0.4, 0.3)) {
            lines = chains(slopes, tolerance, minLength)
            val local = localSlopes(lines)
            if (local.size < 4) break
            applySlopes(slopes, local)
        }
        return lines
    }

    private fun firstAtLeast(x: Double): Int {
        var low = 0
        var high = xs.size
        while (low < high) {
            val mid = (low + high) / 2
            if (xs[mid] < x) low = mid + 1 else high = mid
        }
        return low
    }

    /** Cost of continuing glyph [g] with [o], or null when they are not neighbours on one line. */
    private fun linkCost(
        g: Blob,
        o: Blob,
        slope: Double,
        tolerance: Double,
    ): Double? {
        val h = g.h.toDouble()
        val dx = o.cx - g.cx
        val neighbour = dx > 2 && o.x > g.x + g.w - 0.5 * h
        val alike = o.h > 0.5 * h && o.h < 2 * h
        val d = minOf(abs(o.bottom - g.bottom - slope * dx), abs(o.y - g.y - slope * dx))
        return if (neighbour && alike && d < tolerance * h) dx + 3 * d else null
    }

    private fun bestNext(
        i: Int,
        slope: Double,
        tolerance: Double,
    ): Pair<Int, Double>? {
        val g = glyphs[i]
        val right = (g.x + g.w).toDouble()
        val from = firstAtLeast(right - 0.5 * g.h)
        val to = firstAtLeast(right + 1.5 * g.h)
        var best: Pair<Int, Double>? = null
        for (k in from until to) {
            val j = order[k]
            val cost = linkCost(g, glyphs[j], slope, tolerance)
            if (cost != null && (best == null || cost < best.second)) best = j to cost
        }
        return best
    }

    private fun chains(
        slopes: DoubleArray,
        tolerance: Double,
        minLength: Int,
    ): List<IntArray> {
        val next = IntArray(glyphs.size) { -1 }
        val source = IntArray(glyphs.size) { -1 }
        val cost = DoubleArray(glyphs.size) { Double.MAX_VALUE }
        for (i in glyphs.indices) {
            val found = bestNext(i, slopes[i], tolerance)
            if (found != null && found.second < cost[found.first]) {
                val j = found.first
                if (source[j] >= 0) next[source[j]] = -1
                source[j] = i
                cost[j] = found.second
                next[i] = j
            }
        }
        return glyphs.indices.filter { source[it] < 0 }.mapNotNull { start ->
            val chain = generateSequence(start) { next[it].takeIf { n -> n >= 0 } }.toList()
            chain.takeIf { it.size >= minLength }?.toIntArray()
        }
    }

    /** (x, bottom, slope) samples from sliding windows of the chains. */
    private fun localSlopes(lines: List<IntArray>): List<DoubleArray> {
        val out = ArrayList<DoubleArray>()
        for (line in lines) {
            var i = 0
            while (i < line.size - 8) {
                val part = (i until i + 9).map { glyphs[line[it]] }
                val mx = part.sumOf { it.cx } / 9
                val my = part.sumOf { it.cy } / 9
                val sxx = part.sumOf { (it.cx - mx) * (it.cx - mx) }
                val sxy = part.sumOf { (it.cx - mx) * (it.cy - my) }
                val slope = if (sxx > 0) (sxy / sxx).coerceIn(-0.55, 0.55) else 0.0
                out.add(doubleArrayOf(mx, part.sumOf { it.bottom } / 9, slope))
                i += 4
            }
        }
        return out
    }

    private fun applySlopes(
        slopes: DoubleArray,
        samples: List<DoubleArray>,
    ) {
        val sorted = samples.sortedBy { it[2] }
        val weights = DoubleArray(sorted.size)
        for (i in glyphs.indices) {
            val g = glyphs[i]
            var total = 0.0
            sorted.forEachIndexed { k, s ->
                val dx = s[0] - g.cx
                val dy = 2 * (s[1] - g.bottom)
                total += exp(-(dx * dx + dy * dy) / (2 * 260.0 * 260.0)) + 1e-9
                weights[k] = total
            }
            var k = 0
            while (weights[k] < total / 2) k++
            slopes[i] = sorted[k][2]
        }
    }
}

fun medianHeight(
    glyphs: List<Blob>,
    lines: List<IntArray>,
): Double {
    val heights = lines.flatMap { line -> line.map { glyphs[it].h.toDouble() } }
    return median((heights.ifEmpty { glyphs.map { it.h.toDouble() } }).toDoubleArray())
}
