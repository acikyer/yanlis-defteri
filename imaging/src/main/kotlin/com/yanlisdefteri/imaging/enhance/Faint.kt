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
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

internal const val WEAK = 0.08 * NORM
private const val STRONG = 0.14 * NORM

// share of a mark that must be clearly inked: in company, and on its own
private const val INKED = 0.3
private const val FIRM = 0.5

// a lone mark this tall, in text heights, is a capital or a digit
private const val LETTER = 0.95
private const val SMALL_LETTER = 0.65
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

/** For each box, which others stand no further than [gap] from it, like letters of a word or dashes of a line. */
private fun companyOf(
    boxes: List<Rect>,
    gap: Double,
): List<List<Int>> {
    val found = boxes.map { ArrayList<Int>() }
    val order = boxes.indices.sortedBy { boxes[it].x }
    for ((at, i) in order.withIndex()) {
        val box = boxes[i]
        for (next in at + 1 until order.size) {
            val other = boxes[order[next]]
            if (other.x - box.x - box.width > gap) break
            if (maxOf(other.y - box.y - box.height, box.y - other.y - other.height) <= gap) {
                found[i].add(order[next])
                found[order[next]].add(i)
            }
        }
    }
    return found
}

/** Which boxes are print by the look of their company: letters of a word, or three dashes and more in a line. */
private fun inCompany(
    boxes: List<Rect>,
    textHeight: Double,
): BooleanArray {
    val beside = companyOf(boxes, 0.35 * textHeight)
    return BooleanArray(boxes.size) { i ->
        val letter = maxOf(boxes[i].width, boxes[i].height) >= SMALL_LETTER * textHeight
        (letter && beside[i].isNotEmpty()) || beside[i].size >= 2 || beside[i].any { beside[it].size >= 2 }
    }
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
    val inked =
        (1 until count).filter {
            maxOf(table[5 * it + 2], table[5 * it + 3]) >= 0.4 * textHeight && strong[it] >= INKED * table[5 * it + 4]
        }
    val boxes = inked.map { Rect(table[5 * it], table[5 * it + 1], table[5 * it + 2], table[5 * it + 3]) }
    val lined = inCompany(boxes, textHeight)
    val keep = BooleanArray(count) { it > 0 && maxOf(table[5 * it + 2], table[5 * it + 3]) >= 6 * textHeight }
    // print showing through from the other side comes in soft, scattered bits
    inked.forEachIndexed { i, id ->
        val large = maxOf(boxes[i].width, boxes[i].height) >= LETTER * textHeight
        keep[id] = keep[id] || large || lined[i] || strong[id] >= FIRM * table[5 * id + 4]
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
