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

/** Ink mask (255 = ink) of a gray image; caller owns the result. */
fun inkMask(gray: Mat): Mat =
    withMats { m ->
        val smooth = m.mat()
        Imgproc.GaussianBlur(gray, smooth, org.opencv.core.Size(0.0, 0.0), 1.2)
        val out = Mat()
        Imgproc.adaptiveThreshold(smooth, out, 255.0, Imgproc.ADAPTIVE_THRESH_MEAN_C, Imgproc.THRESH_BINARY_INV, BLOCK, OFFSET)
        out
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
    val mask = inkMask(gray)
    return try {
        glyphs(blobs(mask))
    } finally {
        mask.release()
    }
}
