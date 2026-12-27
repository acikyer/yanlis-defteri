// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.text

import com.yanlisdefteri.imaging.ops.withMats
import org.opencv.core.Mat
import org.opencv.imgproc.Imgproc

/** A connected ink blob; [area] is its pixel count. */
data class Blob(
    val x: Int,
    val y: Int,
    val w: Int,
    val h: Int,
    val area: Int,
) {
    val cx: Double get() = x + w / 2.0
    val cy: Double get() = y + h / 2.0
    val bottom: Double get() = (y + h).toDouble()
}

private const val BLOCK = 51
private const val OFFSET = 14.0
private const val SMOOTHING = 1.2
private const val FINE_SMOOTHING = 0.6

// upper quartile of glyph width over height: above the first, letters have run into words
private const val RUN_TOGETHER = 1.25
private const val APART = 1.1
private const val MIN_SHAPES = 20

private fun maskOf(
    gray: Mat,
    sigma: Double,
): Mat =
    withMats { m ->
        val smooth = m.mat()
        Imgproc.GaussianBlur(gray, smooth, org.opencv.core.Size(0.0, 0.0), sigma)
        val out = Mat()
        Imgproc.adaptiveThreshold(smooth, out, 255.0, Imgproc.ADAPTIVE_THRESH_MEAN_C, Imgproc.THRESH_BINARY_INV, BLOCK, OFFSET)
        out
    }

/** How wide the wider letter shapes of [mask] are; null when there are too few to tell. */
private fun wideness(mask: Mat): Double? {
    val shapes = glyphs(blobs(mask))
    if (shapes.size < MIN_SHAPES) return null
    return shapes.map { it.w.toDouble() / it.h }.sorted()[shapes.size * 3 / 4]
}

/** Ink mask (255 = ink) of a gray image; caller owns the result. */
fun inkMask(gray: Mat): Mat = maskOf(gray, SMOOTHING)

/** Like [inkMask], for reading single letters; caller owns the result. */
private fun letterMask(gray: Mat): Mat {
    val smooth = maskOf(gray, SMOOTHING)
    if ((wideness(smooth) ?: 0.0) <= RUN_TOGETHER) return smooth
    // small serif or narrow print merges under the smoothing, so it gets a finer one if that parts the letters
    val fine = maskOf(gray, FINE_SMOOTHING)
    val parted = (wideness(fine) ?: Double.MAX_VALUE) <= APART
    (if (parted) smooth else fine).release()
    return if (parted) fine else smooth
}

fun blobs(mask: Mat): List<Blob> =
    withMats { m ->
        val labels = m.mat()
        val stats = m.mat()
        val centroids = m.mat()
        val count = Imgproc.connectedComponentsWithStats(mask, labels, stats, centroids, 8)
        val data = IntArray(count * 5)
        stats.get(0, 0, data)
        (1 until count).map { i -> Blob(data[i * 5], data[i * 5 + 1], data[i * 5 + 2], data[i * 5 + 3], data[i * 5 + 4]) }
    }

/** Blobs that look like printed glyphs. */
fun glyphs(all: List<Blob>): List<Blob> =
    all.filter {
        val fill = it.area.toDouble() / (it.w * it.h)
        it.h in 10..74 && it.w in 4..89 && it.area > 40 && fill > 0.18 && fill < 0.95
    }

fun glyphsOf(gray: Mat): List<Blob> {
    val mask = letterMask(gray)
    return try {
        glyphs(blobs(mask))
    } finally {
        mask.release()
    }
}
