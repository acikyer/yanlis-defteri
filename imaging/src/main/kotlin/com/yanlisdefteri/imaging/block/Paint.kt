// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.block

import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.percentile
import com.yanlisdefteri.imaging.ops.resized
import com.yanlisdefteri.imaging.ops.withMats
import com.yanlisdefteri.imaging.text.Blob
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

private const val SHRINK = 0.5
private const val SATURATION = 0.22
private const val BRIGHT = 110.0
private const val PAPER = 0.75

/** Connected coloured areas of the window (bands, frames, printed rules), kept at half size. */
class Paint(
    private val labels: IntArray,
    private val width: Int,
    val patches: List<Blob>,
) {
    /** Share of the columns between [left] and [right] on row [y] that belongs to one of [chosen]. */
    fun cover(
        y: Int,
        left: Double,
        right: Double,
        chosen: Set<Int>,
    ): Double {
        val row = (y * SHRINK).toInt() * width
        val from = (left * SHRINK).toInt().coerceIn(0, width - 1)
        val to = (right * SHRINK).toInt().coerceIn(from + 1, width)
        return (from until to).count { labels.getOrElse(row + it) { 0 } in chosen }.toDouble() / (to - from)
    }

    /** 1 based patch under the centre of [mark], 0 on plain paper. */
    fun under(mark: Blob): Int {
        val at = (mark.cy * SHRINK).toInt() * width + (mark.cx * SHRINK).toInt()
        return labels.getOrElse(at) { 0 }
    }
}

/** Scales the channels so that the paper, the bright bulk of the window, comes out neutral. */
private fun balance(channels: List<Mat>) {
    val paper = channels.map { maxOf(percentile(it.bytes(), PAPER).toDouble(), 1.0) }
    val white = paper.max()
    channels.forEachIndexed { i, channel -> Core.multiply(channel, Scalar(white / paper[i]), channel) }
}

fun paintOf(
    bgr: Mat,
    em: Double,
): Paint =
    withMats { m ->
        val small = m.track(resized(bgr, SHRINK))
        val channels = ArrayList<Mat>()
        Core.split(small, channels)
        channels.forEach { m.track(it) }
        // yellow light and cream paper tint everything, so colour is judged against the paper itself
        balance(channels)
        val top = m.mat()
        val low = m.mat()
        Core.max(channels[0], channels[1], top)
        Core.max(top, channels[2], top)
        Core.min(channels[0], channels[1], low)
        Core.min(low, channels[2], low)
        val spread = m.mat()
        Core.subtract(top, low, spread)
        val floor = m.mat()
        Core.multiply(top, Scalar(SATURATION), floor)
        val mask = m.mat()
        Core.compare(spread, floor, mask, Core.CMP_GT)
        val bright = m.mat()
        Imgproc.threshold(top, bright, BRIGHT, 255.0, Imgproc.THRESH_BINARY)
        Core.bitwise_and(mask, bright, mask)
        val reach = maxOf(3.0, em * SHRINK)
        Imgproc.morphologyEx(mask, mask, Imgproc.MORPH_CLOSE, m.track(Mat.ones(Size(reach, reach), CvType.CV_8U)))
        val labelMat = m.mat()
        val stats = m.mat()
        val count = Imgproc.connectedComponentsWithStats(mask, labelMat, stats, m.mat(), 8)
        val labels = IntArray(labelMat.total().toInt())
        labelMat.get(0, 0, labels)
        val table = IntArray(count * 5)
        stats.get(0, 0, table)

        fun full(value: Int) = (value / SHRINK).toInt()
        val patches =
            (1 until count).map { i ->
                Blob(full(table[i * 5]), full(table[i * 5 + 1]), full(table[i * 5 + 2]), full(table[i * 5 + 3]), 0)
            }
        Paint(labels, labelMat.cols(), patches)
    }
