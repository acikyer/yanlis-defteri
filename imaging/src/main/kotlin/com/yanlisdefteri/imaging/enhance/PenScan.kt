// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.enhance

import com.yanlisdefteri.imaging.ops.Mats
import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.matOfBytes
import com.yanlisdefteri.imaging.ops.withMats
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.imgproc.Imgproc
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sqrt

private const val COLORED: Byte = -1

/** Saturated blue, red or green ink; printed purples, oranges and yellows are not pen colours. */
private fun isPenColor(
    b: Int,
    g: Int,
    r: Int,
): Boolean {
    val max = maxOf(b, g, r)
    val delta = max - minOf(b, g, r)
    if (delta < 0.28f * max || delta < 30 || max > 0.97f * NORM) return false
    val hue =
        when (max) {
            r -> 60f * (g - b) / delta
            g -> 60f * (b - r) / delta + 120
            else -> 60f * (r - g) / delta + 240
        }.let { if (it < 0) it + 360 else it }
    return hue >= 345 || hue <= 15 || hue in 90f..165f || hue in 195f..250f
}

private class Masks(
    val pen: ByteArray,
    val print: ByteArray,
    val solid: ByteArray,
)

private fun masksOf(pixels: ByteArray): Masks {
    val n = pixels.size / 3
    val pen = ByteArray(n)
    val print = ByteArray(n)
    val solid = ByteArray(n)
    for (i in 0 until n) {
        val b = pixels[3 * i].toInt() and 0xff
        val g = pixels[3 * i + 1].toInt() and 0xff
        val r = pixels[3 * i + 2].toInt() and 0xff
        val max = maxOf(b, g, r)
        val delta = max - minOf(b, g, r)
        if (isPenColor(b, g, r)) pen[i] = COLORED
        if (max < 0.55f * NORM && delta < 0.25f * max + 8) print[i] = COLORED
        if (delta > 0.25f * max && delta > 30) solid[i] = COLORED
    }
    return Masks(pen, print, solid)
}

/** A small mark that touches or surrounds print is how an answer gets chosen; it stays. */
private fun isOptionMark(
    stroke: Stroke,
    tally: Tally,
    print: ByteArray,
    cols: Int,
    height: Double,
): Boolean {
    val compact = stroke.w < 7 * height && stroke.h < 4.5 * height
    var inside = 0
    for (y in stroke.y until stroke.y + stroke.h) {
        for (x in stroke.x until stroke.x + stroke.w) if (print[y * cols + x].toInt() != 0) inside++
    }
    return compact && (tally.touchesPrint || inside > 0.02 * height * height)
}

private fun strokesOf(
    mask: Mat,
    m: Mats,
): Labels {
    val labels = m.mat()
    val stats = m.mat()
    val count = Imgproc.connectedComponentsWithStats(mask, labels, stats, m.mat(), 8)
    val ids = IntArray(labels.total().toInt())
    labels.get(0, 0, ids)
    val table = IntArray(count * 5)
    stats.get(0, 0, table)
    val strokes =
        List(count) { Stroke(table[it * 5], table[it * 5 + 1], table[it * 5 + 2], table[it * 5 + 3], table[it * 5 + 4]) }
    return Labels(ids, strokes)
}

private fun dilated(
    mask: Mat,
    size: Int,
    m: Mats,
): Mat {
    val out = m.mat()
    Imgproc.dilate(mask, out, m.track(Mat.ones(size, size, CvType.CV_8U)))
    return out
}

/** Large filled colour areas: the parts of a print that a pen line never forms. */
private fun solidAreas(
    solid: Mat,
    height: Double,
    m: Mats,
): Mat {
    val size = maxOf(3, (0.45 * height).toInt())
    val opened = m.mat()
    Imgproc.morphologyEx(solid, opened, Imgproc.MORPH_OPEN, m.track(Mat.ones(size, size, CvType.CV_8U)))
    return dilated(opened, maxOf(3, (1.2 * height).toInt()), m)
}

private fun tallies(
    found: Labels,
    widths: FloatArray,
    solid: ByteArray,
    print: ByteArray,
    cols: Int,
): Array<Tally> {
    val tallies = Array(found.strokes.size) { Tally() }
    for (i in found.ids.indices) {
        val id = found.ids[i]
        if (id == 0) continue
        val tally = tallies[id]
        tally.add(i % cols, i / cols)
        if (isRidge(widths, i, cols)) tally.ridge.add(i % cols, i / cols, widths[i])
        tally.halfWidth = maxOf(tally.halfWidth, widths[i])
        if (solid[i].toInt() != 0) tally.touchesSolid = true
        if (print[i].toInt() != 0) tally.touchesPrint = true
    }
    return tallies
}

private fun isRidge(
    widths: FloatArray,
    at: Int,
    cols: Int,
): Boolean {
    val own = widths[at]
    for (dy in -1..1) {
        for (dx in -1..1) if (widths.getOrElse(at + dy * cols + dx) { 0f } > own) return false
    }
    return true
}

/** [wipe] marks the freehand pixels, [keptMark] says a coloured answer mark stays on the page. */
class PenScan(
    val wipe: Mat?,
    val keptMark: Boolean,
)

/** The doomed strokes slightly widened, never covering black print. */
private fun wipeMask(
    found: Labels,
    doomed: BooleanArray,
    print: ByteArray,
    like: Mat,
    textHeight: Double,
): Mat =
    withMats { m ->
        val wipe = ByteArray(found.ids.size) { if (doomed[found.ids[it]]) COLORED else 0 }
        val strokes = m.track(matOfBytes(like.rows(), like.cols(), 1, wipe))
        val wide = dilated(strokes, maxOf(3, (0.2 * textHeight).toInt() or 1), m).bytes()
        for (i in wide.indices) if (print[i].toInt() != 0) wide[i] = 0
        matOfBytes(like.rows(), like.cols(), 1, wide)
    }

/** Sorts pen-coloured shapes of a paper-normalized image into answer marks and strokes to wipe. */
fun scanPen(
    normalized: Mat,
    textHeight: Double,
): PenScan =
    withMats { m ->
        val masks = masksOf(normalized.bytes())
        val rows = normalized.rows()
        val cols = normalized.cols()
        val pen = m.track(matOfBytes(rows, cols, 1, masks.pen))
        // too little pen-coloured ink for even one stroke
        if (Core.countNonZero(pen) < textHeight) return@withMats PenScan(null, false)
        val joined = m.mat()
        Imgproc.morphologyEx(pen, joined, Imgproc.MORPH_CLOSE, m.track(Mat.ones(3, 3, CvType.CV_8U)))
        val found = strokesOf(joined, m)
        val distance = m.mat()
        Imgproc.distanceTransform(joined, distance, Imgproc.DIST_L2, 3)
        val widths = FloatArray(found.ids.size)
        distance.get(0, 0, widths)
        val solid = solidAreas(m.track(matOfBytes(rows, cols, 1, masks.solid)), textHeight, m).bytes()
        val print = dilated(m.track(matOfBytes(rows, cols, 1, masks.print)), 3, m).bytes()
        val tallies = tallies(found, widths, solid, print, cols)
        val marks =
            BooleanArray(found.strokes.size) {
                it > 0 && isOptionMark(found.strokes[it], tallies[it], print, cols, textHeight)
            }
        val letters =
            strokesOf(m.track(matOfBytes(rows, cols, 1, masks.print)), m).strokes.drop(1).filter {
                it.h > 0.5 * textHeight && it.h < 2 * textHeight && it.w < 3 * textHeight
            }
        val doomed =
            BooleanArray(found.strokes.size) {
                it > 0 && !marks[it] && isFreehand(it, found, tallies[it], Setting(letters, cols, textHeight))
            }
        // letter-sized colour fringes of black print must not count as a mark
        val kept = found.strokes.indices.any { marks[it] && found.strokes[it].isMarkSized(textHeight) }
        val wipe = if (doomed.none { it }) null else wipeMask(found, doomed, masks.print, normalized, textHeight)
        PenScan(wipe, kept)
    }
