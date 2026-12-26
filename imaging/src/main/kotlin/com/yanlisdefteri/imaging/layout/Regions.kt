// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.layout

import com.yanlisdefteri.imaging.ops.withMats
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

private const val MIN_LINES = 3
private const val MAX_BLOCKS = 8

/** Question blocks separated by wide blank space; one wide box when that is not clear. */
fun blocksOf(
    content: Content,
    width: Int,
    height: Int,
): List<Rect> =
    withMats { m ->
        val h = content.textHeight
        val mask = m.track(Mat.zeros(height, width, CvType.CV_8U))
        for (mark in content.marks) {
            val speck = mark.area < 0.1 * h * h
            if (speck) continue
            val from = Point(mark.x.toDouble(), mark.y.toDouble())
            val to = Point((mark.x + mark.w).toDouble(), (mark.y + mark.h).toDouble())
            Imgproc.rectangle(mask, from, to, Scalar(255.0), -1)
        }
        val reach = Size(maxOf(3.0, 4 * h), maxOf(3.0, 2.6 * h))
        Imgproc.dilate(mask, mask, m.track(Mat.ones(reach, CvType.CV_8U)))
        val contours = ArrayList<MatOfPoint>()
        Imgproc.findContours(mask, contours, m.mat(), Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)
        contours.forEach { m.track(it) }
        val boxes =
            contours
                .map { Imgproc.boundingRect(it) }
                .filter { box ->
                    content.lines.count { line -> box.contains(Point(line[0].cx, line[0].cy)) } >= MIN_LINES
                }.sortedWith(compareBy({ it.y }, { it.x }))
        if (boxes.size in 1..MAX_BLOCKS) boxes else listOf(textBounds(content, width, height))
    }

private fun textBounds(
    content: Content,
    width: Int,
    height: Int,
): Rect {
    val glyphs = content.lines.flatten()
    if (glyphs.isEmpty()) return Rect(0, 0, width, height)
    val pad = content.textHeight.toInt()
    val left = maxOf(0, glyphs.minOf { it.x } - pad)
    val top = maxOf(0, glyphs.minOf { it.y } - pad)
    val right = minOf(width, glyphs.maxOf { it.x + it.w } + pad)
    val bottom = minOf(height, glyphs.maxOf { it.y + it.h } + pad)
    return Rect(left, top, right - left, bottom - top)
}
