// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.enhance

import com.yanlisdefteri.imaging.ops.Mats
import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.matOfBytes
import com.yanlisdefteri.imaging.ops.toGray
import com.yanlisdefteri.imaging.ops.withMats
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

private const val SHARP = 0.2
private const val VISIBLE = 20.0
private const val SHADOW_SIDES = 3
private const val LEFT_SIDE = 1
private const val RIGHT_SIDE = 2
private const val TOP_SIDE = 4
private const val BOTTOM_SIDE = 8

/** The light parts of a printed picture are not paper either, so its whole box is spared. */
internal fun spare(
    labels: IntArray,
    id: Int,
    cols: Int,
    out: ByteArray,
) {
    var left = cols
    var right = 0
    var top = labels.size / cols
    var bottom = 0
    for (i in labels.indices) {
        if (labels[i] != id) continue
        out[i] = -1
        left = minOf(left, i % cols)
        right = maxOf(right, i % cols)
        top = minOf(top, i / cols)
        bottom = maxOf(bottom, i / cols)
    }
    if (2 * (right - left + 1) * (bottom - top + 1) > labels.size) return
    for (y in top..bottom) out.fill(-1, y * cols + left, y * cols + right + 1)
}

private fun square(
    m: Mats,
    size: Int,
): Mat = m.track(Mat.ones(size, size, CvType.CV_8U))

/** Every shadow test asks about the sharp steps of the same picture, so the full size answer is kept. */
class SharpSteps(
    val photo: Mat,
) {
    private val full = HashMap<Int, ByteArray>()

    internal fun at(size: Size): ByteArray =
        withMats { m ->
            val window = maxOf(31, (3 * photo.cols() / size.width).toInt()) or 1
            val steps = full.getOrPut(window) { sharpSteps(photo, window) }
            val sharp = m.track(matOfBytes(photo.rows(), photo.cols(), 1, steps))
            val out = m.mat()
            Imgproc.resize(sharp, out, size, 0.0, 0.0, Imgproc.INTER_NEAREST)
            out.bytes()
        }
}

/** Print changes tone in one sharp step, a cast shadow fades in over its penumbra. */
private fun sharpSteps(
    bgr: Mat,
    reach: Int,
): ByteArray =
    withMats { m ->
        val tone = m.track(toGray(bgr))
        Imgproc.medianBlur(tone, tone, 5)
        Imgproc.GaussianBlur(tone, tone, Size(0.0, 0.0), 1.5)
        // print inside a fill or a shadow is not its edge
        Imgproc.morphologyEx(tone, tone, Imgproc.MORPH_CLOSE, square(m, 15))
        val step = m.mat()
        Imgproc.morphologyEx(tone, step, Imgproc.MORPH_GRADIENT, square(m, 3))
        val window = square(m, reach)
        Imgproc.dilate(step, step, window)
        val high = m.mat()
        Imgproc.dilate(tone, high, window)
        val low = m.mat()
        Imgproc.erode(tone, low, window)
        Core.subtract(high, low, high)
        val limit = m.mat()
        Core.multiply(high, Scalar(SHARP), limit)
        val sharp = m.mat()
        Core.compare(step, limit, sharp, Core.CMP_GT)
        val visible = m.mat()
        Imgproc.threshold(high, visible, VISIBLE, 255.0, Imgproc.THRESH_BINARY)
        Core.bitwise_and(sharp, visible, sharp)
        sharp.bytes()
    }

private fun boundary(
    labels: IntArray,
    cols: Int,
    i: Int,
): Boolean {
    val id = labels[i]
    val x = i % cols
    val beside = (x > 0 && labels[i - 1] != id) || (x < cols - 1 && labels[i + 1] != id)
    return beside || (i >= cols && labels[i - cols] != id) || (i + cols < labels.size && labels[i + cols] != id)
}

/** The sides of the picture that cell [i] lies on. */
private fun sidesAt(
    i: Int,
    cols: Int,
    size: Int,
): Int {
    val x = i % cols
    var out = 0
    if (x == 0) out = out or LEFT_SIDE
    if (x == cols - 1) out = out or RIGHT_SIDE
    if (i < cols) out = out or TOP_SIDE
    if (i >= size - cols) out = out or BOTTOM_SIDE
    return out
}

/** A shadow comes in over three sides or more, a printed band reaches two. */
internal fun printedAreas(
    labels: IntArray,
    count: Int,
    cols: Int,
    sharp: ByteArray,
): BooleanArray {
    val edge = IntArray(count)
    val crisp = IntArray(count)
    val sides = IntArray(count)
    for (i in labels.indices) {
        val id = labels[i]
        sides[id] = sides[id] or sidesAt(i, cols, labels.size)
        if (id != 0 && boundary(labels, cols, i)) {
            edge[id]++
            if (sharp[i].toInt() != 0) crisp[id]++
        }
    }
    return BooleanArray(count) { 2 * crisp[it] > edge[it] && sides[it].countOneBits() < SHADOW_SIDES }
}
