// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.enhance

import com.yanlisdefteri.imaging.ops.Mats
import com.yanlisdefteri.imaging.ops.blurred
import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.matOfBytes
import com.yanlisdefteri.imaging.ops.percentile
import com.yanlisdefteri.imaging.ops.resized
import com.yanlisdefteri.imaging.ops.withMats
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.imgproc.Imgproc

private const val BLUR_SIGMA = 4.0

private fun paperMask(
    small: ByteArray,
    local: ByteArray,
    bare: ByteArray?,
    exclude: ByteArray?,
): ByteArray =
    ByteArray(local.size / 3) {
        val paper = brightest(small, it) > 0.8f * brightest(local, it) && neutral(small, it)
        val shaded = bare != null && bare[it].toInt() == 0
        val excluded = exclude != null && exclude[it].toInt() != 0
        if (paper && !shaded && !excluded) -1 else 0
    }

/** Blends coarse to fine estimates, trusting a finer one only where it saw enough paper. */
private class Accumulator(
    size: Int,
    private val fallback: FloatArray,
) {
    val value = FloatArray(size * 3)
    private var started = false

    fun add(
        weights: FloatArray,
        sums: FloatArray,
    ) {
        for (i in weights.indices) {
            val density = weights[i]
            val trust = ((density - 0.06f) / 0.25f).coerceIn(0f, 1f)
            for (c in 0 until 3) {
                val at = 3 * i + c
                val level = if (density > 1e-4f) sums[at] / density else fallback[c]
                value[at] = if (started) value[at] * (1 - trust) + level * trust else level
            }
        }
        started = true
    }
}

/** A large Gaussian done on a reduced copy, which is far cheaper and equally smooth. */
private fun wideBlur(
    src: Mat,
    sigma: Double,
    m: Mats,
): FloatArray {
    val shrink = minOf(1.0, BLUR_SIGMA / sigma)
    val soft = m.track(blurred(m.track(resized(src, shrink)), sigma * shrink))
    val out = m.mat()
    Imgproc.resize(soft, out, src.size(), 0.0, 0.0, Imgproc.INTER_LINEAR)
    val data = FloatArray((out.total() * out.channels()).toInt())
    out.get(0, 0, data)
    return data
}

/** Average paper colour, used where no paper is anywhere near; a bright level if none was found at all. */
private fun meanPaper(
    masked: Mat,
    mask: Mat,
    closed: ByteArray,
): FloatArray {
    val count = Core.countNonZero(mask)
    if (count == 0) {
        val level = percentile(ByteArray(closed.size / 3) { brightest(closed, it).toByte() }, 0.85)
        return FloatArray(3) { level.toFloat() }
    }
    val sum = Core.sumElems(masked).`val`
    return FloatArray(3) { (sum[it] / count).toFloat() }
}

/** The brightest tone nearby, which dark print does not lower. */
private fun nearbyPeak(
    small: Mat,
    m: Mats,
): Mat {
    val soft = m.track(blurred(small, 1.0))
    Imgproc.dilate(soft, soft, m.track(Mat.ones(19, 19, CvType.CV_8U)))
    return soft
}

private fun spread(
    masked: Mat,
    mask: Mat,
    closed: ByteArray,
    factor: Double,
    m: Mats,
): FloatArray {
    val accumulator = Accumulator(mask.total().toInt(), meanPaper(masked, mask, closed))
    val weights = m.mat()
    mask.convertTo(weights, CvType.CV_32F, 1.0 / 255)
    val sums = m.mat()
    masked.convertTo(sums, CvType.CV_32F)
    for (sigma in doubleArrayOf(60.0, 20.0, 7.0)) {
        val wanted = sigma * factor / 0.2
        accumulator.add(wideBlur(weights, wanted, m), wideBlur(sums, wanted, m))
    }
    return accumulator.value
}

/** Under a shadow bare paper is read in place, and what hides it takes the paper of its own side of the edge. */
private fun shadowedLevels(
    small: Mat,
    paper: ByteArray,
    shadow: Shadow,
    factor: Double,
    m: Mats,
): ByteArray {
    val closed = shadow.closed

    fun from(shaded: Boolean): FloatArray {
        val chosen = ByteArray(paper.size) { if ((shadow.side[it].toInt() != 0) == shaded) paper[it] else 0 }
        val mask = m.track(matOfBytes(small.rows(), small.cols(), 1, chosen))
        val masked = m.mat()
        Core.bitwise_and(small, small, masked, mask)
        return spread(masked, mask, closed, factor, m)
    }
    val lit = from(false)
    val dim = from(true)
    val edge = edgeBand(shadow.side, small.rows(), small.cols(), m)
    val share = FloatArray(paper.size) { if (shadow.side[it].toInt() != 0) 0f else 1f }
    for (i in share.indices) if (edge[i].toInt() != 0) share[i] = litShare(lit, dim, closed, i)
    return ByteArray(closed.size) {
        val pixel = it / 3
        val value = dim[it] + share[pixel] * (lit[it] - dim[it])
        if (shadow.bare[pixel].toInt() != 0) closed[it] else value.toInt().coerceIn(0, 255).toByte()
    }
}

/** In the soft edge of a shadow the light is neither side's; the pixel's own tone places it between them. */
private fun litShare(
    lit: FloatArray,
    dim: FloatArray,
    closed: ByteArray,
    i: Int,
): Float {
    val bright = maxOf(lit[3 * i], lit[3 * i + 1], lit[3 * i + 2])
    val dark = maxOf(dim[3 * i], dim[3 * i + 1], dim[3 * i + 2])
    if (bright <= dark) return 1f
    return ((brightest(closed, i) - dark) / (bright - dark)).coerceIn(0f, 1f)
}

private fun edgeBand(
    side: ByteArray,
    rows: Int,
    cols: Int,
    m: Mats,
): ByteArray {
    val band = m.mat()
    val mask = m.track(matOfBytes(rows, cols, 1, side))
    Imgproc.morphologyEx(mask, band, Imgproc.MORPH_GRADIENT, m.track(Mat.ones(11, 11, CvType.CV_8U)))
    return band.bytes()
}

/** Paper colour under every pixel, spread from the bare paper around it. Caller owns the result. */
fun paperBackground(
    bgr: Mat,
    exclude: Mat?,
    factor: Double,
    steps: SharpSteps = SharpSteps(bgr),
): Mat =
    withMats { m ->
        val small = m.track(resized(bgr, factor))
        val closed = closedPaper(small, m).bytes()
        val skip =
            exclude?.let {
                val shrunk = m.mat()
                Imgproc.resize(it, shrunk, small.size(), 0.0, 0.0, Imgproc.INTER_NEAREST)
                shrunk.bytes()
            }
        val shadow = shadowOn(Sheet(steps, closed, small.rows(), small.cols()), skip, m)
        // a blurred reference would take the dim side of a shadow edge for print
        val local = if (shadow == null) nearbyPeak(small, m).bytes() else closed
        val paper = paperMask(small.bytes(), local, shadow?.bare, skip)
        val mask = m.track(matOfBytes(small.rows(), small.cols(), 1, paper))
        Imgproc.erode(mask, mask, m.track(Mat.ones(3, 3, CvType.CV_8U)))
        val levels =
            if (shadow == null) {
                val masked = m.mat()
                Core.bitwise_and(small, small, masked, mask)
                val value = spread(masked, mask, closed, factor, m)
                ByteArray(value.size) { value[it].toInt().coerceIn(0, 255).toByte() }
            } else {
                shadowedLevels(small, mask.bytes(), shadow, factor, m)
            }
        val estimate = m.track(matOfBytes(small.rows(), small.cols(), 3, levels))
        val out = Mat()
        Imgproc.resize(estimate, out, bgr.size(), 0.0, 0.0, Imgproc.INTER_CUBIC)
        out
    }
