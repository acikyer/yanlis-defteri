// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.enhance

import com.yanlisdefteri.imaging.ops.Mats
import com.yanlisdefteri.imaging.ops.blurred
import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.matOfBytes
import com.yanlisdefteri.imaging.ops.percentile
import com.yanlisdefteri.imaging.ops.withMats
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

internal const val WEAK = 0.08 * NORM
private const val STRONG = 0.14 * NORM
internal const val INK = 0.62 * NORM

private fun square(
    m: Mats,
    size: Int,
): Mat = m.track(Mat.ones(size, size, CvType.CV_8U))

/** The darkest channel, in which pastel print is as visible as gray. */
internal fun darkestChannel(
    bgr: Mat,
    m: Mats,
): Mat {
    val channels = ArrayList<Mat>()
    Core.split(bgr, channels)
    channels.forEach { m.track(it) }
    val out = m.mat()
    Core.min(channels[0], channels[1], out)
    Core.min(out, channels[2], out)
    return out
}

/** 255 on thin marks too light to survive the white point: pale rules, rings, grids and gray print. */
fun strokeMask(
    normalized: Mat,
    textHeight: Double,
): Mat =
    withMats { m ->
        val tone = m.track(blurred(darkestChannel(normalized, m), 0.7))
        val span = maxOf(5, (textHeight * 0.35).toInt() or 1)
        val paper = m.mat()
        Imgproc.morphologyEx(tone, paper, Imgproc.MORPH_CLOSE, square(m, span))
        Core.min(paper, Scalar(NORM.toDouble()), paper)
        val depth = m.mat()
        Core.subtract(paper, tone, depth)
        val weak = m.mat()
        Imgproc.threshold(depth, weak, WEAK, 255.0, Imgproc.THRESH_BINARY)
        // the soft fringe of dark print is already drawn by the text levels
        val ink = m.mat()
        Imgproc.threshold(tone, ink, INK, 255.0, Imgproc.THRESH_BINARY_INV)
        Imgproc.dilate(ink, ink, square(m, span))
        weak.setTo(Scalar(0.0), ink)
        val out = Mat()
        keptStrokes(weak, depth, textHeight, m).copyTo(out)
        out
    }

/** A faint mark counts when it is clearly inked, or runs much further than a letter does. */
private fun keptStrokes(
    weak: Mat,
    depth: Mat,
    textHeight: Double,
    m: Mats,
): Mat {
    val labelMat = m.mat()
    val stats = m.mat()
    val count = Imgproc.connectedComponentsWithStats(weak, labelMat, stats, m.mat(), 8, CvType.CV_32S)
    val labels = IntArray(weak.rows() * weak.cols())
    labelMat.get(0, 0, labels)
    val values = depth.bytes()
    val strong = IntArray(count)
    for (i in labels.indices) if ((values[i].toInt() and 0xff) > STRONG) strong[labels[i]]++
    val table = IntArray(count * 5)
    stats.get(0, 0, table)
    val keep =
        BooleanArray(count) {
            val side = maxOf(table[5 * it + 2], table[5 * it + 3])
            val area = table[5 * it + 4]
            val inked = side >= 0.4 * textHeight && strong[it] >= 0.3 * area
            it > 0 && (inked || side >= 6 * textHeight)
        }
    val out = m.track(matOfBytes(weak.rows(), weak.cols(), 1, ByteArray(labels.size) { if (keep[labels[it]]) -1 else 0 }))
    Imgproc.dilate(out, out, m.track(Mat.ones(Size(3.0, 3.0), CvType.CV_8U)))
    return out
}

/** Puts back the tones of [normalized] that the white point bleached: [strokes] as they are, [fills] level. */
fun keepFaint(
    toned: Mat,
    normalized: Mat,
    strokes: Mat,
    fills: Fills,
) = withMats { m ->
    val soft = m.track(blurred(normalized, 0.8))
    val printed = m.mat()
    soft.convertTo(printed, -1, 255.0 / NORM)
    val kept = m.mat()
    Core.min(printed, toned, kept)
    kept.copyTo(toned, strokes)
    fills.boxes.forEachIndexed { i, box -> levelFill(toned, printed, fills, i + 1, box) }
}
