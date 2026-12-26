// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.enhance

import com.yanlisdefteri.imaging.ops.Mats
import com.yanlisdefteri.imaging.ops.matOfBytes
import com.yanlisdefteri.imaging.ops.percentile
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

private const val STROKE_SPAN = 9.0
private const val LIT = 0.78f
private const val DARK = 0.25f
private const val SHADE_SHARE = 0.04

internal fun brightest(
    pixels: ByteArray,
    i: Int,
): Int = maxOf(pixels[3 * i].toInt() and 0xff, pixels[3 * i + 1].toInt() and 0xff, pixels[3 * i + 2].toInt() and 0xff)

internal fun neutral(
    pixels: ByteArray,
    i: Int,
): Boolean {
    val max = brightest(pixels, i)
    val min = minOf(pixels[3 * i].toInt() and 0xff, pixels[3 * i + 1].toInt() and 0xff, pixels[3 * i + 2].toInt() and 0xff)
    return (max - min) / (max + 1f) < 0.22f
}

/** A shadow falls in from outside the page, so only broad dim areas that reach the border are taken for one. */
private fun shadeMask(
    dim: ByteArray,
    rows: Int,
    cols: Int,
    m: Mats,
): ByteArray {
    val broad = m.track(matOfBytes(rows, cols, 1, dim))
    Imgproc.morphologyEx(broad, broad, Imgproc.MORPH_OPEN, ellipse(m))
    val labelMat = m.mat()
    val count = Imgproc.connectedComponents(broad, labelMat, 8, CvType.CV_32S)
    val labels = IntArray(rows * cols)
    labelMat.get(0, 0, labels)
    val outer = BooleanArray(count)
    for (x in 0 until cols) {
        outer[labels[x]] = true
        outer[labels[(rows - 1) * cols + x]] = true
    }
    for (y in 0 until rows) {
        outer[labels[y * cols]] = true
        outer[labels[y * cols + cols - 1]] = true
    }
    outer[0] = false
    return ByteArray(dim.size) { if (outer[labels[it]]) -1 else 0 }
}

private fun ellipse(m: Mats): Mat = m.track(Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE, Size(STROKE_SPAN, STROKE_SPAN)))

/** 255 where the closed image shows the paper itself, lit or in shadow; null when no shadow falls on the page. */
internal fun shadowedPaper(
    closed: ByteArray,
    rows: Int,
    cols: Int,
    exclude: ByteArray?,
    m: Mats,
): ByteArray? {
    val level = ByteArray(rows * cols) { brightest(closed, it).toByte() }
    val bright = percentile(level, 0.85)
    val dim =
        ByteArray(level.size) {
            val value = level[it].toInt() and 0xff
            if (value < LIT * bright && value > DARK * bright && neutral(closed, it)) -1 else 0
        }
    val shade = shadeMask(dim, rows, cols, m)
    if (shade.count { it.toInt() != 0 } < SHADE_SHARE * level.size) return null
    return ByteArray(level.size) {
        val lit = (level[it].toInt() and 0xff) >= LIT * bright || shade[it].toInt() != 0
        val excluded = exclude != null && exclude[it].toInt() != 0
        if (lit && !excluded && neutral(closed, it)) -1 else 0
    }
}

/** The small image with print closed away; unlike a blur it keeps the edge of a shadow where it is. */
internal fun closedPaper(
    small: Mat,
    m: Mats,
): Mat {
    val out = m.mat()
    Imgproc.morphologyEx(small, out, Imgproc.MORPH_CLOSE, ellipse(m))
    Imgproc.medianBlur(out, out, 5)
    return out
}
