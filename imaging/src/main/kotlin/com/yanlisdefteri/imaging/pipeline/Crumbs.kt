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
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.pow

private const val INK = 214.0
private const val FRINGE = 3
private const val CONTRAST = 30
private const val DESK = 0.25
private const val STROKE = 0.6
private const val CORNER = 0.25
private const val SIDE = 0.25
private const val RIM = 7.0

// a number can survive cleaning only in bits, so specks are checked against [source] before they are removed
internal fun tidyEdges(
    image: Mat,
    source: Mat,
    textHeight: Double,
) = withMats { m ->
    val ink = m.mat()
    Imgproc.threshold(m.track(toGray(image)), ink, INK, 255.0, Imgproc.THRESH_BINARY_INV)
    val parts = componentsOf(ink, m)
    val reach = maxOf(3.0, textHeight)
    val joined = m.mat()
    Imgproc.dilate(ink, joined, m.track(Mat.ones(Size(reach, reach), CvType.CV_8U)))
    val groups = componentsOf(joined, m)
    val marks = markedGroups(parts, groups, image.cols(), textHeight)
    val aligned = image.size() == source.size()
    if (aligned) clearDesk(image, source, textHeight)
    val doomed =
        BooleanArray(groups.boxes.size) {
            it > 0 &&
                isSpeck(groups.boxes[it], marks[it], image, textHeight) &&
                !(aligned && isFaintNumber(marks[it], textHeight) && hasPrintBehind(source, marks[it]))
        }
    if (doomed.any { it }) {
        val mask = m.track(Mat(image.rows(), image.cols(), CvType.CV_8U))
        mask.put(0, 0, ByteArray(groups.labels.size) { if (doomed[groups.labels[it]]) -1 else 0 })
        image.setTo(Scalar(255.0, 255.0, 255.0), mask)
    }
    if (aligned) {
        marks.filterIndexed { i, mark -> !doomed[i] && isFaintNumber(mark, textHeight) }.forEach { restamp(image, source, it) }
    }
}

// far darker than any ink on lit paper, thick and run into a corner is the table, unless it is written on
private fun clearDesk(
    image: Mat,
    source: Mat,
    textHeight: Double,
) = withMats { m ->
    val gray = m.track(toGray(source))
    val limit = DESK * percentile(gray.bytes(), 0.8)
    val dark = m.mat()
    Imgproc.threshold(gray, dark, limit, 255.0, Imgproc.THRESH_BINARY_INV)
    val solid = m.mat()
    val stroke = maxOf(3.0, STROKE * textHeight)
    // pale flecks in the grain are closed first; then letters, rules and axes are too thin to survive the opening
    Imgproc.morphologyEx(dark, solid, Imgproc.MORPH_CLOSE, m.track(Mat.ones(Size(stroke / 2, stroke / 2), CvType.CV_8U)))
    Imgproc.morphologyEx(solid, solid, Imgproc.MORPH_OPEN, m.track(Mat.ones(Size(stroke, stroke), CvType.CV_8U)))
    Core.bitwise_and(solid, dark, solid)
    val cornered = corneredOf(componentsOf(solid, m), gray.size(), textHeight)
    if (cornered.none { it.value }) return@withMats
    val parts = componentsOf(dark, m)
    val seeds = BooleanArray(parts.boxes.size)
    cornered.forEach { (at, table) -> if (table) seeds[parts.labels[at]] = true }
    val desk =
        BooleanArray(parts.boxes.size) {
            it > 0 && seeds[it] && !writtenOn(parts.labels, it, parts.boxes[it], gray.cols(), textHeight)
        }
    if (desk.none { it }) return@withMats
    val mask = m.track(Mat(image.rows(), image.cols(), CvType.CV_8U))
    mask.put(0, 0, ByteArray(parts.labels.size) { if (desk[parts.labels[it]]) -1 else 0 })
    // a rule or an axis that runs into the table is only lost next to it
    Imgproc.dilate(solid, solid, m.track(Mat.ones(Size(stroke, stroke), CvType.CV_8U)))
    Core.bitwise_and(mask, solid, mask)
    Imgproc.dilate(mask, mask, m.track(Mat.ones(Size(RIM, RIM), CvType.CV_8U)))
    image.setTo(Scalar(255.0, 255.0, 255.0), mask)
}

/** One pixel of every solid part found in a corner, with whether it also runs far enough along a side. */
private fun corneredOf(
    solid: Components,
    size: Size,
    textHeight: Double,
): Map<Int, Boolean> {
    val cols = size.width.toInt()
    val rows = size.height.toInt()
    val reach = maxOf(1, (CORNER * textHeight).toInt())
    val found = mutableMapOf<Int, Boolean>()
    for (at in solid.labels.indices) {
        val part = solid.labels[at]
        val x = at % cols
        val y = at / cols
        if (part == 0 || minOf(x, cols - 1 - x) >= reach || minOf(y, rows - 1 - y) >= reach) continue
        val box = solid.boxes[part]
        // a small badge in the corner is content; a table goes on along a side
        found[at] = box.width >= SIDE * cols || box.height >= SIDE * rows
    }
    return found
}

// narrow, at the left edge and with too little ink for a whole letter
private fun isFaintNumber(
    mark: Marked,
    textHeight: Double,
): Boolean {
    val narrow = mark.right - mark.left < 1.5 * textHeight && mark.bottom - mark.top < 1.8 * textHeight
    return mark.weight in 1 until (0.4 * textHeight * textHeight).toInt() && mark.left < textHeight && narrow
}

private fun areaOf(
    mark: Marked,
    image: Mat,
): Rect {
    val left = (mark.left - FRINGE).coerceAtLeast(0)
    val top = (mark.top - FRINGE).coerceAtLeast(0)
    return Rect(left, top, minOf(mark.right + FRINGE, image.cols()) - left, minOf(mark.bottom + FRINGE, image.rows()) - top)
}

// dust has no more print behind it than what is left of it; a pale number has far more
private fun hasPrintBehind(
    source: Mat,
    mark: Marked,
): Boolean =
    withMats { m ->
        val area = areaOf(mark, source)
        val levels = m.track(toGray(m.track(source.submat(area)))).bytes()
        val limit = percentile(levels, 0.8) - CONTRAST
        // the shadow along the page edge is dark too, but unlike a number it runs out of the image
        val edge = m.track(toGray(m.track(source.submat(Rect(0, area.y, FRINGE, area.height))))).bytes()
        percentile(edge, 0.5) >= limit && levels.count { (it.toInt() and 0xff) < limit } >= 2 * mark.weight
    }

private fun restamp(
    image: Mat,
    source: Mat,
    mark: Marked,
) = withMats { m ->
    val rect = areaOf(mark, image)
    val gray = m.track(toGray(m.track(source.submat(rect))))
    val levels = gray.bytes()
    val paper = percentile(levels, 0.8)
    val black = percentile(levels, 0.02)
    // a flat patch has no print to bring back
    if (paper - black < CONTRAST) return@withMats
    val span = 0.95 * paper - black
    // squared, so that the pale strokes come out as dark as the rest of the page
    val table = m.track(Mat(1, 256, CvType.CV_8U))
    table.put(0, 0, ByteArray(256) { (((it - black) / span).coerceIn(0.0, 1.0).pow(2) * 255).toInt().toByte() })
    val print = m.mat()
    Core.LUT(gray, table, print)
    if (image.channels() == 3) Imgproc.cvtColor(print, print, Imgproc.COLOR_GRAY2BGR)
    val view = m.track(image.submat(rect))
    Core.min(view, print, view)
}

// the ink of one group of neighbouring marks
private class Marked {
    var weight = 0
    var lettered = false
    var left = Int.MAX_VALUE
    var top = Int.MAX_VALUE
    var right = 0
    var bottom = 0
}

private fun markedGroups(
    parts: Components,
    groups: Components,
    cols: Int,
    textHeight: Double,
): List<Marked> {
    val marks = List(groups.boxes.size) { Marked() }
    for (i in parts.labels.indices) {
        val part = parts.labels[i]
        if (part == 0) continue
        val mark = marks[groups.labels[i]]
        mark.weight++
        mark.left = minOf(mark.left, i % cols)
        mark.right = maxOf(mark.right, i % cols + 1)
        mark.top = minOf(mark.top, i / cols)
        mark.bottom = maxOf(mark.bottom, i / cols + 1)
        val box = parts.boxes[part]
        if (maxOf(box.width, box.height) >= 0.5 * textHeight) mark.lettered = true
    }
    return marks
}

private fun isSpeck(
    box: Rect,
    mark: Marked,
    image: Mat,
    textHeight: Double,
): Boolean {
    val edge = 2 * textHeight
    val near =
        box.x < edge || box.y < edge || box.x + box.width > image.cols() - edge || box.y + box.height > image.rows() - edge
    // dust strung along a side adds up to much ink without ever making a letter
    val strip = mark.right < 2 * textHeight || mark.left > image.cols() - 2 * textHeight
    return near && !mark.lettered && (strip || mark.weight < 0.2 * textHeight * textHeight)
}

private class Components(
    val labels: IntArray,
    val boxes: List<Rect>,
)

private fun componentsOf(
    mask: Mat,
    m: Mats,
): Components {
    val labelMat = m.mat()
    val stats = m.mat()
    val count = Imgproc.connectedComponentsWithStats(mask, labelMat, stats, m.mat(), 8)
    val labels = IntArray(labelMat.total().toInt())
    labelMat.get(0, 0, labels)
    val table = IntArray(count * 5)
    stats.get(0, 0, table)
    return Components(labels, List(count) { Rect(table[it * 5], table[it * 5 + 1], table[it * 5 + 2], table[it * 5 + 3]) })
}
