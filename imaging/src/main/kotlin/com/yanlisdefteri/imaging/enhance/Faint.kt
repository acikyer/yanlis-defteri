// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.enhance

import com.yanlisdefteri.imaging.ops.Mats
import com.yanlisdefteri.imaging.ops.blurred
import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.matOfBytes
import com.yanlisdefteri.imaging.ops.percentile
import com.yanlisdefteri.imaging.ops.releaseOnFailure
import com.yanlisdefteri.imaging.ops.resized
import com.yanlisdefteri.imaging.ops.withMats
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

private const val SHRINK = 0.25
private const val STEP = 0.045
private const val FILL_DEPTH = 0.94
private const val FILL_FLOOR = 0.5
private const val RING = 8

private const val WEAK = 0.08 * NORM
private const val STRONG = 0.14 * NORM
private const val INK = 0.62 * NORM

private fun square(
    m: Mats,
    size: Int,
): Mat = m.track(Mat.ones(size, size, CvType.CV_8U))

/** The darkest channel, in which pastel print is as visible as gray. */
private fun darkestChannel(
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

/** 255 where the tone is level; a printed fill ends in a step, a light falloff does not. */
private fun levelMask(
    tone: Mat,
    m: Mats,
): Mat {
    val step = m.mat()
    Imgproc.morphologyEx(tone, step, Imgproc.MORPH_GRADIENT, square(m, 3))
    val limit = m.mat()
    Core.multiply(tone, Scalar(STEP), limit)
    val out = m.mat()
    Core.compare(step, limit, out, Core.CMP_LE)
    return out
}

/** Adds component [id] to [kept] if it is darker than what surrounds most of it, unlike paper seen between lines. */
private fun addFill(
    labels: Mat,
    id: Int,
    page: Mat,
    stats: IntArray,
    kept: Mat,
) = withMats { m ->
    // only the reach of the ring is looked at, so a page of boxes stays affordable
    val left = maxOf(0, stats[0] - RING)
    val top = maxOf(0, stats[1] - RING)
    val right = minOf(page.cols(), stats[0] + stats[2] + RING)
    val box = Rect(left, top, right - left, minOf(page.rows(), stats[1] + stats[3] + RING) - top)
    val tone = m.track(page.submat(box))
    val region = m.mat()
    Core.compare(m.track(labels.submat(box)), Scalar(id.toDouble()), region, Core.CMP_EQ)
    val outer = m.mat()
    Imgproc.dilate(region, outer, square(m, 17))
    val inner = m.mat()
    Imgproc.dilate(region, inner, square(m, 7))
    Core.subtract(outer, inner, outer)
    val ring = outer.bytes()
    val inside = region.bytes()
    val values = tone.bytes()

    fun median(mask: ByteArray): Int {
        val chosen = ByteArray(mask.count { it.toInt() != 0 })
        var at = 0
        for (i in mask.indices) if (mask[i].toInt() != 0) chosen[at++] = values[i]
        return if (at == 0) 0 else percentile(chosen, 0.5)
    }
    val own = median(inside)
    val around = median(ring)
    if (own < FILL_DEPTH * around && own > FILL_FLOOR * around) {
        val target = m.track(kept.submat(box))
        Core.bitwise_or(target, region, target)
    }
}

/** 255 over flat, sharply bounded areas darker than the paper around them; caller owns the result. */
fun fillMask(
    bgr: Mat,
    textHeight: Double,
): Mat {
    val out = Mat.zeros(bgr.size(), CvType.CV_8U)
    out.releaseOnFailure { markFills(bgr, textHeight, out) }
    return out
}

private fun markFills(
    bgr: Mat,
    textHeight: Double,
    out: Mat,
) = withMats { m ->
    val tone = m.track(blurred(darkestChannel(m.track(resized(bgr, SHRINK)), m), 0.7))
    val labels = m.mat()
    val stats = m.mat()
    val count = Imgproc.connectedComponentsWithStats(levelMask(tone, m), labels, stats, m.mat(), 4)
    val smallest = 4 * (textHeight * SHRINK) * (textHeight * SHRINK)
    val kept = m.track(Mat.zeros(tone.size(), CvType.CV_8U))
    val printed by lazy {
        val ids = IntArray(tone.rows() * tone.cols())
        labels.get(0, 0, ids)
        printedAreas(ids, count, tone.cols(), sharpSteps(bgr, tone.size(), m))
    }
    for (id in 1 until count) {
        val box = IntArray(5) { stats.get(id, it)[0].toInt() }
        // a shadow comes in from outside the picture, so what reaches the border must be sharp to be print
        val outside = box[0] == 0 || box[1] == 0 || box[0] + box[2] == tone.cols() || box[1] + box[3] == tone.rows()
        if (box[4] < smallest || (outside && !printed[id])) continue
        addFill(labels, id, tone, box, kept)
    }
    // the step around a fill belongs to it, or print inside it gets a white halo
    Imgproc.dilate(kept, kept, square(m, 5))
    Imgproc.resize(kept, out, out.size(), 0.0, 0.0, Imgproc.INTER_NEAREST)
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
    fills: Mat,
) = withMats { m ->
    val soft = m.track(blurred(normalized, 0.8))
    val printed = m.mat()
    soft.convertTo(printed, -1, 255.0 / NORM)
    val kept = m.mat()
    Core.min(printed, toned, kept)
    kept.copyTo(toned, strokes)
    levelFills(toned, printed, fills, m)
}

/** A printed fill has one tone, so a shadow left across it is not repeated in the output. */
private fun levelFills(
    toned: Mat,
    printed: Mat,
    fills: Mat,
    m: Mats,
) {
    val labels = m.mat()
    val stats = m.mat()
    val count = Imgproc.connectedComponentsWithStats(fills, labels, stats, m.mat(), 8, CvType.CV_32S)
    val light = m.mat()
    Imgproc.threshold(m.track(darkestChannel(printed, m)), light, INK * 255.0 / NORM, 255.0, Imgproc.THRESH_BINARY)
    for (id in 1 until count) {
        val box = IntArray(4) { stats.get(id, it)[0].toInt() }
        val rect = Rect(box[0], box[1], box[2], box[3])
        withMats { own ->
            val region = own.mat()
            Core.compare(own.track(labels.submat(rect)), Scalar(id.toDouble()), region, Core.CMP_EQ)
            val paint = own.mat()
            Core.bitwise_and(region, own.track(light.submat(rect)), paint)
            // white print on a dark band leaves no tone to level with
            if (Core.countNonZero(paint) >= Core.countNonZero(region) / 2) {
                val target = own.track(toned.submat(rect))
                val flat = own.track(Mat(target.size(), target.type(), Core.mean(own.track(printed.submat(rect)), paint)))
                Core.min(flat, target, flat)
                flat.copyTo(target, region)
            }
        }
    }
}
