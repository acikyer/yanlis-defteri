// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.enhance

import com.yanlisdefteri.imaging.ops.matOfBytes
import com.yanlisdefteri.imaging.ops.quantile
import com.yanlisdefteri.imaging.ops.withMats
import com.yanlisdefteri.imaging.solve.polyfit
import com.yanlisdefteri.imaging.solve.polyval
import org.opencv.core.MatOfPoint
import org.opencv.imgproc.Imgproc
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sqrt

private const val MARKED: Byte = -1

internal class Labels(
    val ids: IntArray,
    val strokes: List<Stroke>,
)

internal class Stroke(
    val x: Int,
    val y: Int,
    val w: Int,
    val h: Int,
    val area: Int,
) {
    fun isMarkSized(height: Double) = maxOf(w, h) > 1.8 * height && area > 0.2 * height * height
}

/** What the pixels of one stroke tell about it. */
internal class Tally {
    val ridge = Ridge()
    var touchesSolid = false
    var touchesPrint = false
    private var count = 0.0
    private var sumX = 0.0
    private var sumY = 0.0
    private var sumXx = 0.0
    private var sumYy = 0.0
    private var sumXy = 0.0

    fun add(
        x: Int,
        y: Int,
    ) {
        count++
        sumX += x
        sumY += y
        sumXx += x.toDouble() * x
        sumYy += y.toDouble() * y
        sumXy += x.toDouble() * y
    }

    /** Standard deviation across the main axis: small for a ruled line, even a slightly bent one. */
    fun spread(): Double {
        val a = sumXx / count - (sumX / count).pow(2)
        val c = sumYy / count - (sumY / count).pow(2)
        val b = sumXy / count - sumX * sumY / (count * count)
        return sqrt(maxOf(0.0, (a + c - hypot(a - c, 2 * b)) / 2))
    }
}

/** Long, thin, wandering and away from printed pictures; only then is the shape looked at more closely. */
private fun isWandering(
    stroke: Stroke,
    tally: Tally,
    height: Double,
): Boolean {
    val long = maxOf(stroke.w, stroke.h) > 1.8 * height
    val thin = tally.ridge.usualHalfWidth() < 0.2 * height && stroke.area < 0.3 * stroke.w * stroke.h
    val straight = tally.spread() < 0.3 * height
    return long && thin && !straight && !tally.touchesSolid
}

/** What the whole page says around one stroke. */
internal class Setting(
    val letters: List<Stroke>,
    val cols: Int,
    val height: Double,
)

/** Positive evidence of a hand: near the text, open, irregular and of changing width. Unsure means keep. */
internal fun isFreehand(
    id: Int,
    found: Labels,
    tally: Tally,
    page: Setting,
): Boolean {
    val stroke = found.strokes[id]
    val height = page.height
    val handled =
        isWandering(stroke, tally, height) && isByText(stroke, page.letters, height) &&
            widthVaries(tally.ridge, height) && !isSmoothCurve(tally.ridge, height)
    return handled && !enclosesArea(ownPixels(id, found, page.cols), stroke.w, stroke.h)
}

private fun ownPixels(
    id: Int,
    found: Labels,
    cols: Int,
): ByteArray {
    val stroke = found.strokes[id]
    return ByteArray(stroke.w * stroke.h) {
        if (found.ids[(stroke.y + it / stroke.w) * cols + stroke.x + it % stroke.w] == id) MARKED else 0
    }
}

/** The stroke runs over, under or beside a printed letter. */
private fun isByText(
    stroke: Stroke,
    letters: List<Stroke>,
    height: Double,
): Boolean {
    val reach = 3 * height
    return letters.any {
        it.x < stroke.x + stroke.w + reach && stroke.x < it.x + it.w + reach &&
            it.y < stroke.y + stroke.h + reach && stroke.y < it.y + it.h + reach
    }
}

/** Ridge points (stroke centre line) of one coloured shape with the half width at each. */
internal class Ridge {
    val x = ArrayList<Int>()
    val y = ArrayList<Int>()
    val half = ArrayList<Float>()

    fun add(
        atX: Int,
        atY: Int,
        width: Float,
    ) {
        x.add(atX)
        y.add(atY)
        half.add(width)
    }

    // a knot where the pen turns back must not make the whole stroke count as thick
    fun usualHalfWidth(): Double = quantile(DoubleArray(half.size) { half[it].toDouble() }, 0.9)
}

/** Hand drawn lines swell and thin with pressure; printed ones keep one width from end to end. */
internal fun widthVaries(
    ridge: Ridge,
    cell: Double,
): Boolean {
    val cells = HashMap<Long, MutableList<Float>>()
    for (i in ridge.x.indices) {
        val key = (ridge.x[i] / cell).toLong() * 100_000 + (ridge.y[i] / cell).toLong()
        cells.getOrPut(key) { ArrayList() }.add(ridge.half[i])
    }
    val means =
        cells.values
            .filter { it.size >= cell / 3 }
            .map { list -> list.average() }
            .toDoubleArray()
    if (means.size < 5) return false
    val thin = quantile(means, 0.15)
    val thick = quantile(means, 0.85)
    return thick > 1.3 * thin && thick - thin > 0.6
}

/** True for graphs of low degree (lines, parabolas, cubics), which print draws and hands rarely do. */
internal fun isSmoothCurve(
    ridge: Ridge,
    height: Double,
): Boolean {
    // too few points to tell, which counts as smooth
    var smooth = true
    if (ridge.x.size >= 8) {
        val error = cubicError(ridge)
        smooth = error == null || error < 0.2 * height
    }
    return smooth
}

/** Root mean square distance of the ridge from the cubic that fits it best. */
private fun cubicError(ridge: Ridge): Double? {
    val xs = DoubleArray(ridge.x.size) { ridge.x[it].toDouble() }
    val ys = DoubleArray(ridge.y.size) { ridge.y[it].toDouble() }
    val wide = xs.max() - xs.min() >= ys.max() - ys.min()
    val along = if (wide) xs else ys
    val across = if (wide) ys else xs
    return polyfit(along, across, 3)?.let { curve ->
        sqrt(along.indices.sumOf { (across[it] - polyval(curve, along[it])).pow(2) } / along.size)
    }
}

/** True when the shape walls in a sizeable part of its box, like a circle or a polygon. */
internal fun enclosesArea(
    pixels: ByteArray,
    width: Int,
    height: Int,
): Boolean =
    withMats { m ->
        val shape = m.track(matOfBytes(height, width, 1, pixels))
        val contours = ArrayList<MatOfPoint>()
        val tree = m.mat()
        Imgproc.findContours(shape, contours, tree, Imgproc.RETR_CCOMP, Imgproc.CHAIN_APPROX_SIMPLE)
        contours.forEach { m.track(it) }
        val holes = contours.indices.filter { tree.get(0, it)[3] >= 0 }.sumOf { Imgproc.contourArea(contours[it]) }
        holes > 0.25 * width * height
    }
