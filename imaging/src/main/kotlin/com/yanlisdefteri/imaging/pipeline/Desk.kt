// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.pipeline

import com.yanlisdefteri.imaging.ops.Mats
import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.percentile
import com.yanlisdefteri.imaging.ops.toGray
import com.yanlisdefteri.imaging.ops.withMats
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

private const val DESK = 0.25
private const val STROKE = 0.6
private const val CORNER = 0.25
private const val SIDE = 0.25
private const val RIM = 7.0
private const val RAGGED = 1.3
private const val FILLED = 0.45

// far darker than any ink on lit paper is not enough: print can be as black, so the outline has to tell too
internal fun clearDesk(
    image: Mat,
    source: Mat,
    textHeight: Double,
) = withMats { m ->
    val gray = m.track(toGray(source))
    val limit = DESK * percentile(gray.bytes(), 0.8)
    val dark = m.mat()
    Imgproc.threshold(gray, dark, limit, 255.0, Imgproc.THRESH_BINARY_INV)
    // nothing that reaches no corner is a table, and most pictures have light corners
    if (!darkCorner(dark, textHeight)) return@withMats
    val solid = m.mat()
    val stroke = maxOf(3.0, STROKE * textHeight)
    // pale flecks in the grain are closed first; then letters, rules and axes are too thin to survive the opening
    Imgproc.morphologyEx(dark, solid, Imgproc.MORPH_CLOSE, m.track(Mat.ones(Size(stroke / 2, stroke / 2), CvType.CV_8U)))
    Imgproc.morphologyEx(solid, solid, Imgproc.MORPH_OPEN, m.track(Mat.ones(Size(stroke, stroke), CvType.CV_8U)))
    Core.bitwise_and(solid, dark, solid)
    val pieces = componentsOf(solid, m)
    val cornered = corneredOf(pieces, gray.size(), textHeight)
    if (cornered.isEmpty()) return@withMats
    val parts = componentsOf(dark, m)
    val desk = BooleanArray(pieces.boxes.size)
    cornered.forEach { (piece, at) ->
        val part = parts.labels[at]
        val box = parts.boxes[part]
        desk[piece] =
            isTableShaped(pieces, piece, gray.size(), textHeight) &&
            !framing(parts.labels, part, box, gray.cols(), textHeight) &&
            !writtenOn(parts.labels, part, box, gray.cols(), textHeight)
    }
    if (desk.none { it }) return@withMats
    val mask = m.track(Mat(image.rows(), image.cols(), CvType.CV_8U))
    mask.put(0, 0, ByteArray(pieces.labels.size) { if (desk[pieces.labels[it]]) -1 else 0 })
    // the ragged rim goes too, but a rule or an axis that runs into the table is only lost next to it
    Imgproc.dilate(mask, mask, m.track(Mat.ones(Size(stroke, stroke), CvType.CV_8U)))
    Core.bitwise_and(mask, dark, mask)
    Imgproc.dilate(mask, mask, m.track(Mat.ones(Size(RIM, RIM), CvType.CV_8U)))
    image.setTo(Scalar(255.0, 255.0, 255.0), mask)
}

private fun cornerReach(textHeight: Double): Int = maxOf(1, (CORNER * textHeight).toInt())

private fun darkCorner(
    dark: Mat,
    textHeight: Double,
): Boolean =
    withMats { m ->
        val width = minOf(cornerReach(textHeight), dark.cols())
        val height = minOf(cornerReach(textHeight), dark.rows())
        listOf(0, dark.cols() - width).any { x ->
            listOf(0, dark.rows() - height).any { y -> Core.countNonZero(m.track(dark.submat(Rect(x, y, width, height)))) > 0 }
        }
    }

/** Every solid part that reaches a corner and runs along a side, with one of its corner pixels. */
private fun corneredOf(
    solid: Components,
    size: Size,
    textHeight: Double,
): Map<Int, Int> {
    val cols = size.width.toInt()
    val rows = size.height.toInt()
    val reach = cornerReach(textHeight)
    val found = mutableMapOf<Int, Int>()
    for (at in solid.labels.indices) {
        val part = solid.labels[at]
        val x = at % cols
        val y = at / cols
        if (part == 0 || minOf(x, cols - 1 - x) >= reach || minOf(y, rows - 1 - y) >= reach) continue
        val box = solid.boxes[part]
        // a small badge in the corner is content; a table goes on along a side
        if (box.width >= SIDE * cols || box.height >= SIDE * rows) found[part] = at
    }
    return found
}

// print has a smooth outline; the table either frays or is cut off by the page edge along a whole side
private fun isTableShaped(
    solid: Components,
    part: Int,
    size: Size,
    textHeight: Double,
): Boolean =
    withMats { m ->
        val box = solid.boxes[part]
        val cols = size.width.toInt()
        val shape = m.track(Mat(box.height, box.width, CvType.CV_8U))
        shape.put(
            0,
            0,
            ByteArray(box.width * box.height) {
                val at = (box.y + it / box.width) * cols + box.x + it % box.width
                if (solid.labels[at] == part) -1 else 0
            },
        )
        val outline = outlineOf(shape, m)
        val band =
            (box.height >= size.height - textHeight && box.width <= SIDE * size.width) ||
                (box.width >= size.width - textHeight && box.height <= SIDE * size.height)
        (band && Imgproc.contourArea(outline) >= FILLED * box.area()) || raggedness(outline, textHeight, m) > RAGGED
    }

private fun outlineOf(
    shape: Mat,
    m: Mats,
): MatOfPoint {
    val found = mutableListOf<MatOfPoint>()
    Imgproc.findContours(shape, found, m.mat(), Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_NONE)
    found.forEach { m.track(it) }
    return found.maxBy { Imgproc.contourArea(it) }
}

/** How much longer [outline] is than the few straight sides that follow it. */
private fun raggedness(
    outline: MatOfPoint,
    textHeight: Double,
    m: Mats,
): Double {
    val points = m.track(MatOfPoint2f())
    outline.convertTo(points, CvType.CV_32F)
    val straight = m.track(MatOfPoint2f())
    Imgproc.approxPolyDP(points, straight, textHeight, true)
    return Imgproc.arcLength(points, true) / maxOf(1.0, Imgproc.arcLength(straight, true))
}
