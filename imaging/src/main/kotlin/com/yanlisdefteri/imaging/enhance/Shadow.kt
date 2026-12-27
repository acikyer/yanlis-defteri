// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.enhance

import com.yanlisdefteri.imaging.ops.Mats
import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.matOfBytes
import com.yanlisdefteri.imaging.ops.percentile
import com.yanlisdefteri.imaging.ops.resized
import com.yanlisdefteri.imaging.ops.withMats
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

/** A shadow falls in from outside the page, soft edged; other broad dim areas are print. */
private fun shadeMask(
    dim: ByteArray,
    rows: Int,
    cols: Int,
    sharp: ByteArray,
    m: Mats,
    spared: ByteArray? = null,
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
    val printed = printedAreas(labels, count, cols, sharp)
    for (id in 1 until count) {
        if (!printed[id] || !outer[id]) continue
        outer[id] = false
        if (spared != null) spare(labels, id, cols, spared)
    }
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

/** The picture at full size and its small copy with print closed away. */
internal class Sheet(
    val steps: SharpSteps,
    val closed: ByteArray,
    val rows: Int,
    val cols: Int,
)

/** Which cells of [level] belong to the paper itself, shaded or not. */
private fun barePaper(
    closed: ByteArray,
    level: ByteArray,
    bright: Int,
    shade: ByteArray,
    exclude: ByteArray?,
): ByteArray =
    ByteArray(level.size) {
        val lit = (level[it].toInt() and 0xff) >= LIT * bright || shade[it].toInt() != 0
        val excluded = exclude != null && exclude[it].toInt() != 0
        if (lit && !excluded && neutral(closed, it)) -1 else 0
    }

/** Null when no shadow falls on the page; [printed] collects the dim border areas that are print. */
internal fun shadowOn(
    sheet: Sheet,
    exclude: ByteArray?,
    m: Mats,
    printed: ByteArray? = null,
): Shadow? {
    val closed = sheet.closed
    val level = ByteArray(sheet.rows * sheet.cols) { brightest(closed, it).toByte() }
    val bright = percentile(level, 0.85)
    val dim = BooleanArray(level.size) { dimmed(level[it].toInt() and 0xff, bright) }
    val grey = ByteArray(level.size) { if (dim[it] && neutral(closed, it)) -1 else 0 }
    if (!broadEnough(grey)) return null
    val sharp = sheet.steps.at(Size(sheet.cols.toDouble(), sheet.rows.toDouble()))
    val shade = shadeMask(grey, sheet.rows, sheet.cols, sharp, m, printed)
    return if (broadEnough(shade)) {
        val dimmedArea = ByteArray(level.size) { if (dim[it]) -1 else 0 }
        val side = shadeMask(dimmedArea, sheet.rows, sheet.cols, sharp, m)
        Shadow(closed, barePaper(closed, level, bright, shade, exclude), side)
    } else {
        null
    }
}

private fun broadEnough(mask: ByteArray): Boolean = mask.count { it.toInt() != 0 } >= SHADE_SHARE * mask.size

/** 255 over printed pictures that reach the border and are as dim as a shadow; caller owns the result. */
internal fun borderPictures(
    bgr: Mat,
    factor: Double,
    steps: SharpSteps = SharpSteps(bgr),
): Mat =
    withMats { m ->
        val small = m.track(resized(bgr, factor))
        val printed = ByteArray(small.rows() * small.cols())
        shadowOn(Sheet(steps, closedPaper(small, m).bytes(), small.rows(), small.cols()), null, m, printed)
        val mask = m.track(matOfBytes(small.rows(), small.cols(), 1, printed))
        val out = Mat()
        Imgproc.resize(mask, out, bgr.size(), 0.0, 0.0, Imgproc.INTER_NEAREST)
        out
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
