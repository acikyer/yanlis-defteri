// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.pipeline

import com.yanlisdefteri.imaging.ops.median
import com.yanlisdefteri.imaging.ops.toGray
import com.yanlisdefteri.imaging.ops.withMats
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

private const val PEN_LEVEL = 90.0
private const val TINT = 30.0
private const val FRINGE = 3
private const val INK = 214.0

/** Maps a rectangle of the analysis window into the rendered question, [scale] times larger. */
internal fun placed(
    rect: Rect,
    found: Rect,
    scale: Double,
    image: Mat,
): Rect {
    val left = ((rect.x - found.x) * scale).toInt().coerceIn(0, image.cols())
    val top = ((rect.y - found.y) * scale).toInt().coerceIn(0, image.rows())
    val right = ((rect.x + rect.width - found.x) * scale).toInt().coerceIn(left, image.cols())
    val bottom = ((rect.y + rect.height - found.y) * scale).toInt().coerceIn(top, image.rows())
    return Rect(left, top, right - left, bottom - top)
}

/** Whitens printed rule pieces in the raw render; pen ink, being dark and colourless, stays. */
internal fun eraseRules(
    image: Mat,
    rules: List<Rect>,
) {
    for (rule in rules) {
        val left = (rule.x - FRINGE).coerceAtLeast(0)
        val top = (rule.y - FRINGE).coerceAtLeast(0)
        val right = (rule.x + rule.width + FRINGE).coerceAtMost(image.cols())
        val bottom = (rule.y + rule.height + FRINGE).coerceAtMost(image.rows())
        if (right <= left || bottom <= top) continue
        withMats { m ->
            val view = m.track(image.submat(top, bottom, left, right))
            val gray = m.track(toGray(view))
            val channels = ArrayList<Mat>()
            Core.split(view, channels)
            channels.forEach { m.track(it) }
            val high = m.mat()
            val low = m.mat()
            Core.max(channels[0], channels[2], high)
            Core.min(channels[0], channels[2], low)
            Core.subtract(high, low, high)
            val tinted = m.mat()
            Core.compare(high, Scalar(TINT), tinted, Core.CMP_GT)
            val light = m.mat()
            Core.compare(gray, Scalar(PEN_LEVEL), light, Core.CMP_GT)
            Core.bitwise_or(light, tinted, light)
            view.setTo(Scalar(255.0, 255.0, 255.0), light)
        }
    }
}

/** Which connected components of the ink touch any of the kept rectangles. */
private fun wantedLabels(
    labels: IntArray,
    cols: Int,
    count: Int,
    kept: List<Rect>,
): BooleanArray {
    val wanted = BooleanArray(count)
    for (rect in kept) {
        for (y in rect.y until rect.y + rect.height) {
            for (x in rect.x until rect.x + rect.width) wanted[labels[y * cols + x]] = true
        }
    }
    return wanted
}

/** True for a component that stays within [depth] of the border it touches. */
private fun hugsBorder(
    box: Rect,
    image: Size,
    depth: Double,
): Boolean {
    val right = box.x + box.width
    val bottom = box.y + box.height
    val atLeft = box.x <= 1
    val atRight = right >= image.width - 1
    val fromSide = (atLeft && right < depth) || (atRight && box.x > image.width - depth)
    val fromEnd = (box.y <= 1 && bottom < depth) || (bottom >= image.height - 1 && box.y > image.height - depth)
    val spine = (atLeft || atRight) && box.width < depth
    return fromSide || fromEnd || spine
}

/** Ink that runs in from the crop border and touches nothing of the question is a cut off neighbour. */
internal fun dropEdgeScraps(
    image: Mat,
    kept: List<Rect>,
) = withMats { m ->
    val ink = m.mat()
    Imgproc.threshold(m.track(toGray(image)), ink, INK, 255.0, Imgproc.THRESH_BINARY_INV)
    val labelMat = m.mat()
    val stats = m.mat()
    val count = Imgproc.connectedComponentsWithStats(ink, labelMat, stats, m.mat(), 8)
    val labels = IntArray(labelMat.total().toInt())
    labelMat.get(0, 0, labels)
    val table = IntArray(count * 5)
    stats.get(0, 0, table)
    val wanted = wantedLabels(labels, image.cols(), count, kept)
    // scraps stay close to the border they came in from; anything reaching further is left alone
    val depth = 2.5 * median(DoubleArray(kept.size) { kept[it].height.toDouble() })
    val doomed =
        BooleanArray(count) {
            val box = Rect(table[it * 5], table[it * 5 + 1], table[it * 5 + 2], table[it * 5 + 3])
            it > 0 && !wanted[it] && hugsBorder(box, image.size(), depth)
        }
    if (doomed.none { it }) return@withMats
    val mask = m.track(Mat(image.rows(), image.cols(), CvType.CV_8U))
    mask.put(0, 0, ByteArray(labels.size) { if (doomed[labels[it]]) -1 else 0 })
    Imgproc.dilate(mask, mask, m.track(Mat.ones(FRINGE + 2, FRINGE + 2, CvType.CV_8U)))
    image.setTo(Scalar(255.0, 255.0, 255.0), mask)
}
