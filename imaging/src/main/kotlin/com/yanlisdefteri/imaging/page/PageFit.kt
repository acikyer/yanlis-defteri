// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.page

import com.yanlisdefteri.imaging.ops.median
import com.yanlisdefteri.imaging.ops.quantile
import com.yanlisdefteri.imaging.solve.LevenbergMarquardt
import com.yanlisdefteri.imaging.solve.polyfit
import kotlin.math.abs
import kotlin.math.atan

/** Image-space polyline that must map to one page row; interleaved x, y. */
class Row(
    val points: DoubleArray,
) {
    val size: Int get() = points.size / 2
}

/** Two image points that must share the same page column. */
class Vertical(
    val ax: Double,
    val ay: Double,
    val bx: Double,
    val by: Double,
    val weight: Double,
)

class Fit(
    val params: DoubleArray,
    val medianError: Double,
    val p95Error: Double,
)

private const val VERTICAL_WEIGHT = 100.0
private val CURL_PENALTY = doubleArrayOf(1.0, 2.0, 4.0, 8.0, 16.0, 32.0)

class PageFitter(
    private val model: PageModel,
    private val rows: List<Row>,
) {
    private val total = rows.sumOf { it.size }
    private val meanX = rows.sumOf { row -> (0 until row.size).sumOf { row.points[2 * it] } } / total
    private val meanY = rows.sumOf { row -> (0 until row.size).sumOf { row.points[2 * it + 1] } } / total

    fun initial(curlTerms: Int): DoubleArray {
        val p = DoubleArray(5 + curlTerms)
        val slopes =
            rows.mapNotNull { row ->
                val x = DoubleArray(row.size) { row.points[2 * it] }
                polyfit(x, DoubleArray(row.size) { row.points[2 * it + 1] }, 1)?.get(1)
            }
        p[2] = atan(median(slopes.toDoubleArray()))
        p[3] = (meanX - model.width / 2.0) / model.focal
        p[4] = (meanY - model.height / 2.0) / model.focal
        return p
    }

    private fun residuals(
        params: DoubleArray,
        verticals: List<Vertical>,
    ): DoubleArray {
        val pose = model.Pose(params)
        val curl = params.size - 5
        val out = DoubleArray(total + verticals.size + 4 + curl)
        val page = DoubleArray(3)
        var n = 0
        for (row in rows) {
            val v = DoubleArray(row.size)
            val scale = DoubleArray(row.size)
            for (i in 0 until row.size) {
                pose.inverse(row.points[2 * i], row.points[2 * i + 1], page)
                v[i] = page[1]
                scale[i] = model.focal / page[2]
            }
            val mean = v.average()
            for (i in v.indices) out[n++] = (v[i] - mean) * scale[i]
        }
        val other = DoubleArray(3)
        for (line in verticals) {
            pose.inverse(line.ax, line.ay, page)
            pose.inverse(line.bx, line.by, other)
            out[n++] = line.weight * (page[0] - other[0]) / maxOf(abs(page[1] - other[1]), 1e-6) * VERTICAL_WEIGHT
        }
        pose.inverse(meanX, meanY, page)
        out[n++] = page[0] * model.focal * 0.1
        out[n++] = page[1] * model.focal * 0.1
        for (i in 0 until curl) out[n++] = 0.02 * model.focal * 0.02 * params[5 + i] * CURL_PENALTY[i]
        out[n++] = params[0] * 3
        out[n] = params[1] * 3
        return out
    }

    /** Frees curl terms gradually (1, 2, all) so the pose settles before the page bends. */
    fun fit(
        start: DoubleArray,
        verticals: List<Vertical> = emptyList(),
    ): Fit {
        val terms = start.size - 5
        var params = start.copyOf()
        for (active in intArrayOf(1, 2, terms)) {
            val fixed = params
            val free = minOf(start.size, 5 + active)
            val expand = { q: DoubleArray -> DoubleArray(fixed.size) { if (it < free) q[it] else fixed[it] } }
            val solver = LevenbergMarquardt({ q -> residuals(expand(q), verticals) })
            params = expand(solver.solve(fixed.copyOf(free)))
        }
        val error = residuals(params, verticals)
        val magnitude = DoubleArray(total) { abs(error[it]) }
        return Fit(params, median(magnitude), quantile(magnitude, 0.95))
    }
}
