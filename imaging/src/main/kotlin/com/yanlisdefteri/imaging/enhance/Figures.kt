// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.enhance

import com.yanlisdefteri.imaging.ops.Mats
import com.yanlisdefteri.imaging.ops.blurred
import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.matOfBytes
import com.yanlisdefteri.imaging.ops.resized
import com.yanlisdefteri.imaging.ops.withMats
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfInt
import org.opencv.core.MatOfPoint
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

private fun kernel(
    m: Mats,
    size: Int,
): Mat = m.track(Mat.ones(size, size, CvType.CV_8U))

private fun contoursOf(
    mask: Mat,
    m: Mats,
): List<MatOfPoint> {
    val found = ArrayList<MatOfPoint>()
    Imgproc.findContours(mask, found, m.mat(), Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)
    found.forEach { m.track(it) }
    return found
}

/** 255 where a pixel is coloured (given saturation) or clearly darker than paper. */
private fun inkyMask(
    normalized: ByteArray,
    size: Size,
    saturationLimit: Float,
    darkLimit: Int,
    m: Mats,
): Pair<Mat, Mat> {
    val n = (size.width * size.height).toInt()
    val saturation = ByteArray(n)
    val value = ByteArray(n)
    for (i in 0 until n) {
        val b = normalized[3 * i].toInt() and 0xff
        val g = normalized[3 * i + 1].toInt() and 0xff
        val r = normalized[3 * i + 2].toInt() and 0xff
        val max = maxOf(b, g, r)
        saturation[i] = ((max - minOf(b, g, r)) * 255 / (max + 1)).toByte()
        value[i] = max.toByte()
    }
    val sat = m.track(matOfBytes(size.height.toInt(), size.width.toInt(), 1, saturation))
    val max = m.track(matOfBytes(size.height.toInt(), size.width.toInt(), 1, value))
    Imgproc.GaussianBlur(sat, sat, Size(0.0, 0.0), 1.0)
    Imgproc.GaussianBlur(max, max, Size(0.0, 0.0), 1.5)
    val colored = m.mat()
    Imgproc.threshold(sat, colored, saturationLimit * 255.0, 255.0, Imgproc.THRESH_BINARY)
    val dark = m.mat()
    Imgproc.threshold(max, dark, darkLimit.toDouble(), 255.0, Imgproc.THRESH_BINARY_INV)
    return colored to dark
}

/** Paper is taken from the less saturated bright pixels. */
private fun evenlyLit(
    small: Mat,
    m: Mats,
): ByteArray {
    val pixels = small.bytes()
    val n = pixels.size / 3
    val value = ByteArray(n)
    val saturation = FloatArray(n)
    val histogram = IntArray(1001)
    for (i in 0 until n) {
        val b = pixels[3 * i].toInt() and 0xff
        val g = pixels[3 * i + 1].toInt() and 0xff
        val r = pixels[3 * i + 2].toInt() and 0xff
        val max = maxOf(b, g, r)
        value[i] = max.toByte()
        saturation[i] = (max - minOf(b, g, r)) / (max + 1f)
        histogram[(saturation[i] * 1000).toInt()]++
    }
    var rank = (n * 0.4).toInt()
    var limit = 0
    while (limit < 1000 && rank >= histogram[limit]) rank -= histogram[limit++]
    val local = m.track(matOfBytes(small.rows(), small.cols(), 1, value.copyOf()))
    Imgproc.GaussianBlur(local, local, Size(0.0, 0.0), 1.0)
    Imgproc.dilate(local, local, kernel(m, 45))
    val around = local.bytes()
    val paper =
        ByteArray(n) {
            val bright = (value[it].toInt() and 0xff) > 0.6f * (around[it].toInt() and 0xff)
            if (saturation[it] < limit / 1000f + 0.06f && bright) -1 else 0
        }
    val mask = m.track(matOfBytes(small.rows(), small.cols(), 1, paper))
    Imgproc.erode(mask, mask, kernel(m, 3))
    val masked = m.mat()
    Core.bitwise_and(small, small, masked, mask)
    val density = m.track(blurred(mask, 14.0)).bytes()
    val sums = m.track(blurred(masked, 14.0)).bytes()
    return ByteArray(pixels.size) {
        val d = (density[it / 3].toInt() and 0xff) / 255f
        // too little paper nearby to divide by: leave the pixel as it is
        val level = if (d < 0.05f) 255f else maxOf((sums[it].toInt() and 0xff) / d, 15f)
        ((pixels[it].toInt() and 0xff) * NORM / level).toInt().coerceAtMost(255).toByte()
    }
}

/** Paper-normalized copy of a small BGR image. */
private fun roughlyFlat(
    steps: SharpSteps,
    small: Mat,
    shadowAware: Boolean,
    m: Mats,
): ByteArray {
    val shadowed =
        shadowAware && shadowOn(Sheet(steps, closedPaper(small, m).bytes(), small.rows(), small.cols()), null, m) != null
    if (!shadowed) return evenlyLit(small, m)
    val paper = m.track(paperBackground(small, null, 1.0, steps)).bytes()
    val pixels = small.bytes()
    return ByteArray(pixels.size) {
        ((pixels[it].toInt() and 0xff) * NORM / maxOf(paper[it].toInt() and 0xff, 15)).coerceAtMost(255).toByte()
    }
}

/** Picture outlines; block finding reads the crop as it looks, only cleaning must not tone a shadow edge as a picture. */
fun figureHulls(
    bgr: Mat,
    scale: Double,
    shadowAware: Boolean = false,
    steps: SharpSteps = SharpSteps(bgr),
): Mat =
    withMats { m ->
        val small = m.track(resized(bgr, 0.1 / scale.coerceIn(0.3, 3.0)))
        val (colored, dark) = inkyMask(roughlyFlat(steps, small, shadowAware, m), small.size(), 0.2f, (NORM * 0.76).toInt(), m)
        Imgproc.morphologyEx(dark, dark, Imgproc.MORPH_OPEN, kernel(m, 9))
        val union = m.mat()
        Core.bitwise_or(colored, dark, union)
        Imgproc.morphologyEx(union, union, Imgproc.MORPH_OPEN, kernel(m, 3))
        Imgproc.morphologyEx(union, union, Imgproc.MORPH_CLOSE, kernel(m, 13))
        val hulls = m.track(Mat.zeros(union.size(), CvType.CV_8U))
        for (contour in contoursOf(union, m)) {
            val box = Imgproc.boundingRect(contour)
            if (Imgproc.contourArea(contour) < 250 || minOf(box.width, box.height) < 12) continue
            val indices = m.track(MatOfInt())
            Imgproc.convexHull(contour, indices)
            val points = contour.toArray()
            val hull = m.track(MatOfPoint())
            hull.fromList(List<Point>(indices.rows()) { points[indices.get(it, 0)[0].toInt()] })
            Imgproc.fillPoly(hulls, listOf(hull), Scalar(255.0))
        }
        Imgproc.dilate(hulls, hulls, kernel(m, 5))
        val out = Mat()
        Imgproc.resize(hulls, out, bgr.size(), 0.0, 0.0, Imgproc.INTER_NEAREST)
        out
    }

/** The inked parts inside the picture outlines, given the paper-normalized image. */
fun figureMask(
    normalized: Mat,
    hulls: Mat,
    scale: Double,
): Mat =
    withMats { m ->
        val tight = tightMask(normalized, scale, m)
        val out = Mat()
        Imgproc.resize(tight, out, normalized.size(), 0.0, 0.0, Imgproc.INTER_NEAREST)
        Core.bitwise_and(out, hulls, out)
        val rim = maxOf(3, (19 * scale).toInt())
        Imgproc.dilate(out, out, kernel(m, rim))
        out
    }

private fun tightMask(
    normalized: Mat,
    scale: Double,
    m: Mats,
): Mat {
    val quarter = m.track(resized(normalized, 0.25))
    val blur = m.track(blurred(quarter, 0.8 * scale))
    val (colored, dark) = inkyMask(blur.bytes(), blur.size(), 0.13f, (NORM * 0.62).toInt(), m)
    val union = m.mat()
    Core.bitwise_or(colored, dark, union)
    val close = maxOf(3, (21 * scale).toInt())
    Imgproc.morphologyEx(union, union, Imgproc.MORPH_CLOSE, kernel(m, close))
    val full = m.track(Mat.zeros(union.size(), CvType.CV_8U))
    val big = contoursOf(union, m).filter { Imgproc.contourArea(it) > 56 * scale * scale }
    Imgproc.drawContours(full, big, -1, Scalar(255.0), -1)
    return full
}
