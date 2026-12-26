// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.enhance

import com.yanlisdefteri.imaging.ops.Mats
import com.yanlisdefteri.imaging.ops.blurred
import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.matOfBytes
import com.yanlisdefteri.imaging.ops.resized
import com.yanlisdefteri.imaging.ops.withMats
import org.opencv.core.Mat
import org.opencv.imgproc.Imgproc

private const val BLUR_SIGMA = 4.0

private fun paperMask(
    small: ByteArray,
    local: ByteArray,
    exclude: ByteArray?,
): ByteArray =
    ByteArray(local.size) { i ->
        val b = small[3 * i].toInt() and 0xff
        val g = small[3 * i + 1].toInt() and 0xff
        val r = small[3 * i + 2].toInt() and 0xff
        val max = maxOf(b, g, r)
        val saturation = (max - minOf(b, g, r)) / (max + 1f)
        val paper = max > 0.8f * (local[i].toInt() and 0xff) && saturation < 0.22f
        val excluded = exclude != null && exclude[i].toInt() != 0
        (if (paper && !excluded) 255 else 0).toByte()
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

/** Average paper colour, used where no paper is anywhere near. */
private fun meanPaper(
    masked: Mat,
    mask: Mat,
): FloatArray {
    val count =
        maxOf(
            1,
            org.opencv.core.Core
                .countNonZero(mask),
        )
    val sum =
        org.opencv.core.Core
            .sumElems(masked)
            .`val`
    return FloatArray(3) { (sum[it] / count).toFloat() }
}

/** Paper colour under every pixel, estimated from bright neutral areas; caller owns the BGR result. */
fun paperBackground(
    bgr: Mat,
    exclude: Mat?,
    factor: Double,
): Mat =
    withMats { m ->
        val small = m.track(resized(bgr, factor))
        val max = m.mat()
        val channels = ArrayList<Mat>()
        org.opencv.core.Core
            .split(small, channels)
        channels.forEach { m.track(it) }
        org.opencv.core.Core
            .max(channels[0], channels[1], max)
        org.opencv.core.Core
            .max(max, channels[2], max)
        val local = m.track(blurred(max, 1.0))
        Imgproc.dilate(local, local, m.track(Mat.ones(19, 19, org.opencv.core.CvType.CV_8U)))
        val skip =
            exclude?.let {
                val shrunk = m.mat()
                Imgproc.resize(it, shrunk, small.size(), 0.0, 0.0, Imgproc.INTER_NEAREST)
                shrunk.bytes()
            }
        val mask = m.track(matOfBytes(small.rows(), small.cols(), 1, paperMask(small.bytes(), local.bytes(), skip)))
        Imgproc.erode(mask, mask, m.track(Mat.ones(3, 3, org.opencv.core.CvType.CV_8U)))
        val masked = m.mat()
        org.opencv.core.Core
            .bitwise_and(small, small, masked, mask)
        val accumulator = Accumulator(mask.total().toInt(), meanPaper(masked, mask))
        val weights = m.mat()
        mask.convertTo(weights, org.opencv.core.CvType.CV_32F, 1.0 / 255)
        val sums = m.mat()
        masked.convertTo(sums, org.opencv.core.CvType.CV_32F)
        for (sigma in doubleArrayOf(60.0, 20.0, 7.0)) {
            val wanted = sigma * factor / 0.2
            accumulator.add(wideBlur(weights, wanted, m), wideBlur(sums, wanted, m))
        }
        val levels =
            ByteArray(accumulator.value.size) {
                accumulator.value[it]
                    .toInt()
                    .coerceIn(0, 255)
                    .toByte()
            }
        val estimate = m.track(matOfBytes(small.rows(), small.cols(), 3, levels))
        val out = Mat()
        Imgproc.resize(estimate, out, bgr.size(), 0.0, 0.0, Imgproc.INTER_CUBIC)
        out
    }
