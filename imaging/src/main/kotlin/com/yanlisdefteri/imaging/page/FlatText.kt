// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.page

import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.solve.solveLinear
import com.yanlisdefteri.imaging.text.Blob
import com.yanlisdefteri.imaging.text.LineLinker
import com.yanlisdefteri.imaging.text.glyphsOf
import com.yanlisdefteri.imaging.text.medianHeight
import org.opencv.core.Mat
import org.opencv.core.Rect
import org.opencv.imgproc.Imgproc
import kotlin.math.abs
import kotlin.math.sqrt

class FlatText(
    val window: PageWindow,
    val gray: ByteArray,
    val glyphs: List<Blob>,
    val lines: List<IntArray>,
)

fun flatText(
    gray: Mat,
    pose: PageModel.Pose,
    scale: Double,
    region: Rect,
): FlatText? {
    val box = pageBox(pose, outlineOf(region))
    val width = ((box[2] - box[0]) * scale).toInt()
    val height = ((box[3] - box[1]) * scale).toInt()
    val longest = 2 * (gray.cols() + gray.rows())
    if (width !in 32..longest || height !in 32..longest) return null
    val window = PageWindow(box[0], box[1], width, height, scale)
    val flat = renderPage(gray, pose, window, Imgproc.INTER_LINEAR)
    val glyphs = glyphsOf(flat)
    val lines = LineLinker(glyphs).link()
    val data = flat.bytes()
    flat.release()
    return FlatText(window, data, glyphs, lines)
}

fun back(
    pose: PageModel.Pose,
    window: PageWindow,
): (Double, Double, DoubleArray) -> Unit = { x, y, out -> pose.forward(window.u(x), window.v(y), out) }

/** Vertical constraints from stroke slants, after rejecting outliers against a planar trend. */
fun verticalsOf(
    text: FlatText,
    pose: PageModel.Pose,
): List<Vertical> {
    val found = slants(text.gray, text.window.width, text.glyphs, text.lines)
    val trend = (if (found.size > 3) planarTrend(found, text.window) else null) ?: return emptyList()
    val reach = 1.5 * medianHeight(text.glyphs, text.lines)
    val map = back(pose, text.window)
    val top = DoubleArray(2)
    val bottom = DoubleArray(2)
    return found.filterIndexed { i, _ -> abs(trend[i]) < 0.1 }.map {
        map(it.x + it.shear * reach, it.y - reach, top)
        map(it.x - it.shear * reach, it.y + reach, bottom)
        Vertical(top[0], top[1], bottom[0], bottom[1], sqrt(it.confidence))
    }
}

/** Residual of every slant against a robustly weighted plane. */
private fun planarTrend(
    found: List<Slant>,
    window: PageWindow,
): DoubleArray? {
    val weights = DoubleArray(found.size) { found[it].confidence }
    val rest = DoubleArray(found.size)
    repeat(15) {
        val a = Array(3) { DoubleArray(3) }
        val b = DoubleArray(3)
        found.forEachIndexed { i, s ->
            val row = doubleArrayOf(1.0, s.x / window.width, s.y / window.height)
            val w = weights[i] * weights[i]
            for (r in 0 until 3) {
                b[r] += w * row[r] * s.shear
                for (c in 0 until 3) a[r][c] += w * row[r] * row[c]
            }
        }
        for (d in 0 until 3) a[d][d] += 1e-9
        val c =
            com.yanlisdefteri.imaging.solve
                .solveLinear(a, b) ?: return null
        found.forEachIndexed { i, s ->
            rest[i] = s.shear - c[0] - c[1] * s.x / window.width - c[2] * s.y / window.height
            weights[i] = s.confidence / (1 + (rest[i] / 0.05) * (rest[i] / 0.05))
        }
    }
    return rest
}
