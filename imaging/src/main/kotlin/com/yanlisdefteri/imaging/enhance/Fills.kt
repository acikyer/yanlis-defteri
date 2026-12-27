// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.enhance

import com.yanlisdefteri.imaging.ops.Mats
import com.yanlisdefteri.imaging.ops.blurred
import com.yanlisdefteri.imaging.ops.bytes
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
import kotlin.math.ceil
import kotlin.math.floor

private const val SHRINK = 0.25
private const val STEP = 0.045
private const val FILL_DEPTH = 0.94
private const val FILL_FLOOR = 0.5
private const val RING = 8

private fun square(
    m: Mats,
    size: Int,
): Mat = m.track(Mat.ones(size, size, CvType.CV_8U))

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

/** Darker than what surrounds most of it, unlike paper seen between lines. */
private fun isFill(
    region: Mat,
    tone: Mat,
    m: Mats,
): Boolean {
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
    return own < FILL_DEPTH * around && own > FILL_FLOOR * around
}

/** The printed fills of a page, each under its own id from 1. */
class Fills(
    // the pixels a fill covers, including the step around it
    val owner: Mat,
    // the pixels its tone is read from, without that step
    val core: Mat,
    val boxes: List<Rect>,
) {
    /** 255 over every fill; caller owns the result. */
    fun mask(): Mat {
        val out = Mat()
        Core.compare(owner, Scalar(0.0), out, Core.CMP_GT)
        return out
    }

    fun release() {
        owner.release()
        core.release()
    }
}

/** Flat, sharply bounded areas darker than the paper around them; caller releases the result. */
fun fillMask(
    bgr: Mat,
    textHeight: Double,
): Fills {
    val owner = Mat.zeros(bgr.size(), CvType.CV_16U)
    return owner.releaseOnFailure {
        val core = Mat.zeros(bgr.size(), CvType.CV_16U)
        core.releaseOnFailure { Fills(owner, core, markFills(bgr, textHeight, owner, core)) }
    }
}

private fun markFills(
    bgr: Mat,
    textHeight: Double,
    owner: Mat,
    core: Mat,
): List<Rect> =
    withMats { m ->
        val tone = m.track(blurred(darkestChannel(m.track(resized(bgr, SHRINK)), m), 0.7))
        val labels = m.mat()
        val stats = m.mat()
        val count = Imgproc.connectedComponentsWithStats(levelMask(tone, m), labels, stats, m.mat(), 4)
        val smallest = 4 * (textHeight * SHRINK) * (textHeight * SHRINK)
        val kept = m.track(Mat.zeros(tone.size(), CvType.CV_16U))
        val printed by lazy {
            val ids = IntArray(tone.rows() * tone.cols())
            labels.get(0, 0, ids)
            printedAreas(ids, count, tone.cols(), sharpSteps(bgr, tone.size(), m))
        }
        val boxes = ArrayList<Rect>()
        for (id in 1 until count) {
            val box = IntArray(5) { stats.get(id, it)[0].toInt() }
            // a shadow comes in from outside the picture, so what reaches the border must be sharp to be print
            val outside = box[0] == 0 || box[1] == 0 || box[0] + box[2] == tone.cols() || box[1] + box[3] == tone.rows()
            val candidate = box[4] >= smallest && (!outside || printed[id])
            val around = grown(Rect(box[0], box[1], box[2], box[3]), RING, tone.size())
            if (candidate && markFill(labels, id, tone, around, kept)) {
                boxes.add(grown(scaled(around, tone.size(), bgr.size()), 0, bgr.size()))
            }
        }
        spread(kept, owner, core, m)
        boxes
    }

/** Numbers component [id] in [kept] if it is a fill; only [around] it is looked at. */
private fun markFill(
    labels: Mat,
    id: Int,
    tone: Mat,
    around: Rect,
    kept: Mat,
): Boolean =
    withMats { m ->
        val region = m.mat()
        Core.compare(m.track(labels.submat(around)), Scalar(id.toDouble()), region, Core.CMP_EQ)
        val fill = isFill(region, m.track(tone.submat(around)), m)
        if (fill) {
            val next = Core.minMaxLoc(kept).maxVal + 1
            m.track(kept.submat(around)).setTo(Scalar(next), region)
        }
        fill
    }

/** Scales the fills up to the page, growing them into what no fill covers yet. */
private fun spread(
    kept: Mat,
    owner: Mat,
    core: Mat,
    m: Mats,
) {
    // the step around a fill belongs to it, or print inside it gets a white halo
    val wide = m.mat()
    Imgproc.dilate(kept, wide, square(m, 5))
    val free = m.mat()
    Core.compare(kept, Scalar(0.0), free, Core.CMP_EQ)
    val all = m.mat()
    kept.copyTo(all)
    wide.copyTo(all, free)
    Imgproc.resize(all, owner, owner.size(), 0.0, 0.0, Imgproc.INTER_NEAREST)
    Imgproc.resize(kept, core, core.size(), 0.0, 0.0, Imgproc.INTER_NEAREST)
}

private fun grown(
    box: Rect,
    by: Int,
    size: Size,
): Rect {
    val left = maxOf(0, box.x - by)
    val top = maxOf(0, box.y - by)
    val right = minOf(size.width.toInt(), box.x + box.width + by)
    val bottom = minOf(size.height.toInt(), box.y + box.height + by)
    return Rect(left, top, right - left, bottom - top)
}

private fun scaled(
    box: Rect,
    from: Size,
    to: Size,
): Rect {
    val x = to.width / from.width
    val y = to.height / from.height
    val left = floor(box.x * x).toInt()
    val top = floor(box.y * y).toInt()
    return Rect(left, top, ceil((box.x + box.width) * x).toInt() - left, ceil((box.y + box.height) * y).toInt() - top)
}

/** A printed fill has one tone, so a shadow left across it is not repeated in the output. */
internal fun levelFill(
    toned: Mat,
    printed: Mat,
    fills: Fills,
    id: Int,
    box: Rect,
) = withMats { m ->
    val own = m.mat()
    Core.compare(m.track(fills.core.submat(box)), Scalar(id.toDouble()), own, Core.CMP_EQ)
    val source = m.track(printed.submat(box))
    val light = m.mat()
    Imgproc.threshold(m.track(darkestChannel(source, m)), light, INK * 255.0 / NORM, 255.0, Imgproc.THRESH_BINARY)
    val paint = m.mat()
    Core.bitwise_and(own, light, paint)
    // white print on a dark band leaves no tone to level with
    if (Core.countNonZero(paint) >= Core.countNonZero(own) / 2) {
        val target = m.track(toned.submat(box))
        val flat = m.track(Mat(target.size(), target.type(), Core.mean(source, paint)))
        Core.min(flat, target, flat)
        val region = m.mat()
        Core.compare(m.track(fills.owner.submat(box)), Scalar(id.toDouble()), region, Core.CMP_EQ)
        flat.copyTo(target, region)
    }
}
