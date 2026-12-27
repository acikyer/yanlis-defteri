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

/** A cast shadow: [bare] is the paper itself, lit or not; [side] everything the shadow covers, whatever its colour. */
internal class Shadow(
    val closed: ByteArray,
    val bare: ByteArray,
    val side: ByteArray,
)

private fun dimmed(
    value: Int,
    bright: Int,
): Boolean = value < LIT * bright && value > DARK * bright

/** Null when no shadow falls on the page. */
internal fun shadowOn(
    closed: ByteArray,
    rows: Int,
    cols: Int,
    exclude: ByteArray?,
    m: Mats,
): Shadow? {
    val level = ByteArray(rows * cols) { brightest(closed, it).toByte() }
    val bright = percentile(level, 0.85)
    val dim = BooleanArray(level.size) { dimmed(level[it].toInt() and 0xff, bright) }
    val shade = shadeMask(ByteArray(level.size) { if (dim[it] && neutral(closed, it)) -1 else 0 }, rows, cols, m)
    if (shade.count { it.toInt() != 0 } < SHADE_SHARE * level.size) return null
    val bare =
        ByteArray(level.size) {
            val lit = (level[it].toInt() and 0xff) >= LIT * bright || shade[it].toInt() != 0
            val excluded = exclude != null && exclude[it].toInt() != 0
            if (lit && !excluded && neutral(closed, it)) -1 else 0
        }
    return Shadow(closed, bare, shadeMask(ByteArray(level.size) { if (dim[it]) -1 else 0 }, rows, cols, m))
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
