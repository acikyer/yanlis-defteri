// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.ops

import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

/** Releases every Mat created through it, so native memory never waits for the garbage collector. */
class Mats : AutoCloseable {
    private val owned = ArrayList<Mat>()

    fun <T : Mat> track(mat: T): T {
        owned.add(mat)
        return mat
    }

    fun mat(): Mat = track(Mat())

    override fun close() {
        owned.forEach { it.release() }
        owned.clear()
    }
}

inline fun <T> withMats(block: (Mats) -> T): T = Mats().use(block)

/** Caller owns the result. */
fun toGray(src: Mat): Mat {
    val out = Mat()
    when (src.channels()) {
        1 -> src.copyTo(out)
        4 -> Imgproc.cvtColor(src, out, Imgproc.COLOR_BGRA2GRAY)
        else -> Imgproc.cvtColor(src, out, Imgproc.COLOR_BGR2GRAY)
    }
    return out
}

/** Clockwise quarter turns; caller owns the result. */
fun rotateQuarter(
    src: Mat,
    turns: Int,
): Mat {
    val out = Mat()
    when (Math.floorMod(turns, 4)) {
        1 -> Core.rotate(src, out, Core.ROTATE_90_CLOCKWISE)
        2 -> Core.rotate(src, out, Core.ROTATE_180)
        3 -> Core.rotate(src, out, Core.ROTATE_90_COUNTERCLOCKWISE)
        else -> src.copyTo(out)
    }
    return out
}

/** Caller owns the result. */
fun resized(
    src: Mat,
    scale: Double,
): Mat {
    val out = Mat()
    val size = Size(maxOf(1.0, Math.round(src.cols() * scale).toDouble()), maxOf(1.0, Math.round(src.rows() * scale).toDouble()))
    val method = if (scale < 1) Imgproc.INTER_AREA else Imgproc.INTER_CUBIC
    Imgproc.resize(src, out, size, 0.0, 0.0, method)
    return out
}

/** Caller owns the result. */
fun blurred(
    src: Mat,
    sigma: Double,
): Mat {
    val out = Mat()
    Imgproc.GaussianBlur(src, out, Size(0.0, 0.0), sigma)
    return out
}

fun Mat.bytes(): ByteArray {
    val data = ByteArray((total() * channels()).toInt())
    if (isContinuous) {
        get(0, 0, data)
    } else {
        val copy = clone()
        copy.get(0, 0, data)
        copy.release()
    }
    return data
}

fun matOfBytes(
    rows: Int,
    cols: Int,
    channels: Int,
    data: ByteArray,
): Mat {
    val out = Mat(rows, cols, CvType.CV_8UC(channels))
    out.put(0, 0, data)
    return out
}

fun percentile(
    gray: ByteArray,
    fraction: Double,
): Int {
    val hist = IntArray(256)
    for (b in gray) hist[b.toInt() and 0xff]++
    var left = (gray.size * fraction).toLong()
    for (v in 0..255) {
        left -= hist[v]
        if (left < 0) return v
    }
    return 255
}

fun median(values: DoubleArray): Double = quantile(values, 0.5)

fun quantile(
    values: DoubleArray,
    fraction: Double,
): Double {
    if (values.isEmpty()) return 0.0
    val sorted = values.sortedArray()
    val pos = fraction * (sorted.size - 1)
    val low = pos.toInt()
    val high = minOf(low + 1, sorted.size - 1)
    return sorted[low] + (sorted[high] - sorted[low]) * (pos - low)
}
