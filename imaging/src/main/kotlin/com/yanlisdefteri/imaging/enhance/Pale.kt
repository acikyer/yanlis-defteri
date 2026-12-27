// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.enhance

import com.yanlisdefteri.imaging.ops.Mats
import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.matOfBytes
import com.yanlisdefteri.imaging.ops.percentile
import com.yanlisdefteri.imaging.ops.releaseOnFailure
import com.yanlisdefteri.imaging.ops.resized
import com.yanlisdefteri.imaging.ops.withMats
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc
import kotlin.math.abs

private const val SHRINK = 0.25
private const val TINT = 7

/** Colour distance of every pixel from the paper's own cast; 0 where the pixel is too dark to be a pale fill. */
private fun tintOf(
    steps: SharpSteps,
    small: Mat,
    m: Mats,
): ByteArray {
    val lab = m.mat()
    Imgproc.cvtColor(small, lab, Imgproc.COLOR_BGR2Lab)
    val pixels = lab.bytes()
    val n = pixels.size / 3
    val light = ByteArray(n) { pixels[3 * it] }
    val bright = percentile(light, 0.6)
    // the shaded half of a fill is as much part of it as the lit half
    val shaded = shadowOn(Sheet(steps, closedPaper(small, m).bytes(), small.rows(), small.cols()), null, m) != null
    val floor = if (shaded) 0.35 else 0.75
    // fills are darker than bare paper, so the brightest pixels tell the cast of the light
    val top = percentile(light, 0.85)
    val paper = BooleanArray(n) { (light[it].toInt() and 0xff) >= top }

    fun cast(channel: Int): Int {
        val values = ByteArray(paper.count { it })
        var at = 0
        for (i in 0 until n) if (paper[i]) values[at++] = pixels[3 * i + channel]
        return percentile(values, 0.5)
    }
    val paperA = cast(1)
    val paperB = cast(2)
    return ByteArray(n) {
        val pale = (light[it].toInt() and 0xff) > floor * bright
        val distance = abs((pixels[3 * it + 1].toInt() and 0xff) - paperA) + abs((pixels[3 * it + 2].toInt() and 0xff) - paperB)
        (if (pale) minOf(distance, 255) else 0).toByte()
    }
}

/** A printed fill ends sharply; a colour cast of the light fades out and is not kept. */
private fun hasEdge(
    region: Mat,
    tint: Mat,
    m: Mats,
): Boolean {
    val kernel = m.track(Mat.ones(5, 5, CvType.CV_8U))
    val grown = m.mat()
    Imgproc.dilate(region, grown, kernel)
    val ring = m.mat()
    Core.subtract(grown, region, ring)
    val core = m.mat()
    Imgproc.erode(region, core, kernel)
    val rim = m.mat()
    Core.subtract(region, core, rim)
    return Core.countNonZero(ring) > 0 && Core.mean(tint, ring).`val`[0] < 0.6 * Core.mean(tint, rim).`val`[0]
}

/** 255 over large, faintly coloured, sharply bounded areas of [bgr]; caller owns the result. */
fun paleMask(
    bgr: Mat,
    textHeight: Double,
    steps: SharpSteps = SharpSteps(bgr),
): Mat {
    val out = Mat.zeros(bgr.size(), CvType.CV_8U)
    if (bgr.channels() != 3) return out
    out.releaseOnFailure { markPale(steps, textHeight, out) }
    return out
}

private fun markPale(
    steps: SharpSteps,
    textHeight: Double,
    out: Mat,
) = withMats { m ->
    val small = m.track(resized(steps.photo, SHRINK))
    val tint = m.track(matOfBytes(small.rows(), small.cols(), 1, tintOf(steps, small, m)))
    val mask = m.mat()
    Imgproc.threshold(tint, mask, TINT.toDouble(), 255.0, Imgproc.THRESH_BINARY)
    Imgproc.morphologyEx(mask, mask, Imgproc.MORPH_OPEN, m.track(Mat.ones(5, 5, CvType.CV_8U)))
    Imgproc.morphologyEx(mask, mask, Imgproc.MORPH_CLOSE, m.track(Mat.ones(7, 7, CvType.CV_8U)))
    val labels = m.mat()
    val stats = m.mat()
    val count = Imgproc.connectedComponentsWithStats(mask, labels, stats, m.mat(), 8)
    val smallest = 6 * (textHeight * SHRINK) * (textHeight * SHRINK)
    val kept = m.track(Mat.zeros(mask.size(), CvType.CV_8U))
    for (id in 1 until count) {
        if (stats.get(id, Imgproc.CC_STAT_AREA)[0] < smallest) continue
        val region = m.mat()
        Core.compare(labels, Scalar(id.toDouble()), region, Core.CMP_EQ)
        if (hasEdge(region, tint, m)) Core.bitwise_or(kept, region, kept)
    }
    Imgproc.resize(kept, out, out.size(), 0.0, 0.0, Imgproc.INTER_NEAREST)
}
