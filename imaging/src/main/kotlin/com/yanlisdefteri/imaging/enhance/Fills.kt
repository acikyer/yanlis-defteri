// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.enhance

import com.yanlisdefteri.imaging.ops.Mats
import com.yanlisdefteri.imaging.ops.blurred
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
private const val RING = 8
private const val NARROWEST = 0.2
private const val SOLID = 0.7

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

/** The reduced page [tone], where it is [level], and the paper [peak] around each of its pixels. */
internal class Flatness(
    val tone: Mat,
    val level: Mat,
    val peak: Mat,
)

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
        val level = levelMask(tone, m)
        val count = Imgproc.connectedComponentsWithStats(level, labels, stats, m.mat(), 4)
        val smallest = 4 * (textHeight * SHRINK) * (textHeight * SHRINK)
        val narrowest = NARROWEST * textHeight * SHRINK
        val page = Flatness(tone, level, paperPeak(tone, textHeight, m))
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
            // the blurred step around a fill is not level, which would leave a small square under the size
            val rim = if (minOf(box[2], box[3]) >= textHeight * SHRINK) 4 * (box[2] + box[3] + 4) else 0
            val wide = box[4] + rim >= smallest
            // a small one has to be a solid shape, unlike a blotch of show-through
            val shaped = wide || box[4] >= SOLID * box[2] * box[3]
            val candidate = shaped && minOf(box[2], box[3]) >= narrowest && (!outside || printed[id])
            val around = grown(Rect(box[0], box[1], box[2], box[3]), RING, tone.size())
            if (candidate && markFill(labels, id, page, Area(around, wide), kept)) {
                boxes.add(grown(scaled(around, tone.size(), bgr.size()), 0, bgr.size()))
            }
        }
        val filled = m.mat()
        kept.copyTo(filled)
        closeLetterGaps(kept, filled, 3 * textHeight * SHRINK, dimmerThanPaper(tone, page.peak, m), m)
        spread(kept, filled, owner, core, m)
        boxes
    }

/** Where a component lies, and whether it is [wide] enough to be judged against what is next to it. */
private class Area(
    val around: Rect,
    val wide: Boolean,
)

/** Numbers component [id] in [kept] if it is a fill; only around it is looked at. */
private fun markFill(
    labels: Mat,
    id: Int,
    page: Flatness,
    area: Area,
    kept: Mat,
): Boolean =
    withMats { m ->
        val region = m.mat()
        Core.compare(m.track(labels.submat(area.around)), Scalar(id.toDouble()), region, Core.CMP_EQ)
        val cut = { whole: Mat -> m.track(whole.submat(area.around)) }
        val fill = isFill(region, Flatness(cut(page.tone), cut(page.level), cut(page.peak)), area.wide, m)
        if (fill) {
            val next = Core.minMaxLoc(kept).maxVal + 1
            cut(kept).setTo(Scalar(next), region)
        }
        fill
    }

/** Scales the fills up to the page, growing them into what no fill covers yet. */
private fun spread(
    kept: Mat,
    filled: Mat,
    owner: Mat,
    core: Mat,
    m: Mats,
) {
    // the step around a fill belongs to it, or print inside it gets a white halo
    val wide = m.mat()
    Imgproc.dilate(filled, wide, square(m, 5))
    val all = m.mat()
    filled.copyTo(all)
    val bare = m.mat()
    Core.compare(all, Scalar(0.0), bare, Core.CMP_EQ)
    wide.copyTo(all, bare)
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
        val tone = Core.mean(source, paint)
        val flat = m.track(Mat(target.size(), target.type(), tone))
        Core.min(flat, target, flat)
        keepLighter(flat, source, target, tone, m)
        val region = m.mat()
        Core.compare(m.track(fills.owner.submat(box)), Scalar(id.toDouble()), region, Core.CMP_EQ)
        flat.copyTo(target, region)
    }
}

/** White and pale print on a fill keeps its own tone, or levelling would paint over it. */
private fun keepLighter(
    flat: Mat,
    source: Mat,
    target: Mat,
    tone: Scalar,
    m: Mats,
) {
    val limit = tone.`val`.take(source.channels()).min() + WEAK * 255.0 / NORM
    val lighter = m.mat()
    Imgproc.threshold(m.track(darkestChannel(source, m)), lighter, limit, 255.0, Imgproc.THRESH_BINARY)
    // the soft rim of a letter is part of it
    Imgproc.dilate(lighter, lighter, square(m, 3))
    // the tones were read through a blur, which greys thin white strokes
    val crisp = m.mat()
    Core.addWeighted(source, 2.0, m.track(blurred(source, 0.8)), -1.0, 0.0, crisp)
    Core.min(crisp, target, crisp)
    crisp.copyTo(flat, lighter)
}
