// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.block

import com.yanlisdefteri.imaging.enhance.figureHulls
import com.yanlisdefteri.imaging.ops.median
import com.yanlisdefteri.imaging.ops.toGray
import com.yanlisdefteri.imaging.ops.withMats
import com.yanlisdefteri.imaging.text.Blob
import com.yanlisdefteri.imaging.text.LineLinker
import com.yanlisdefteri.imaging.text.blobs
import com.yanlisdefteri.imaging.text.glyphs
import com.yanlisdefteri.imaging.text.inkMask
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.Point
import org.opencv.imgproc.Imgproc

/** The window size and the rough question outline inside it. */
class Hint(
    val polygon: List<Point>,
    val box: Blob,
    val width: Int,
    val height: Int,
)

/** The printed marks and their typical letter height. */
class Print(
    val em: Double,
    val marks: List<Blob>,
    val letters: List<Blob>,
    val chains: List<List<Blob>>,
)

/** Every mark of a flattened analysis window and where the asked question roughly is. */
class Sheet(
    private val print: Print,
    val figures: List<Blob>,
    val paint: Paint,
    private val hint: Hint,
) {
    val width: Int get() = hint.width
    val height: Int get() = hint.height
    val hintBox: Blob get() = hint.box
    val em: Double get() = print.em
    val marks: List<Blob> get() = print.marks
    val letters: List<Blob> get() = print.letters
    val chains: List<List<Blob>> get() = print.chains

    /** True inside the hint; [inset] pulls the test in from the left and right hint edges. */
    fun inside(
        x: Double,
        y: Double,
        inset: Double = 0.0,
    ): Boolean =
        polygonHolds(hint.polygon, x, y) &&
            (inset == 0.0 || (x - hintBox.x > inset && hintBox.x + hintBox.w - x > inset))

    fun inside(mark: Blob): Boolean = inside(mark.cx, mark.cy)

    /** A picture lying within the hint; one that runs off the window is page background, not a picture. */
    fun holds(mark: Blob): Boolean {
        val cut = mark.x <= 4 || mark.y <= 2 || mark.x + mark.w >= width - 4 || mark.y + mark.h >= height - 2
        return !cut && held(mark) > 0.7
    }

    /** Beside the text column a picture counts only away from the sides of the hint, where neighbours show. */
    fun wellInside(mark: Blob): Boolean = held(mark) > 0.6 && inside(mark.cx, mark.cy, 0.1 * hintBox.w)

    /** Share of the box of [mark] that lies within the box of the hint. */
    fun held(mark: Blob): Double {
        val w = minOf(mark.x + mark.w, hintBox.x + hintBox.w) - maxOf(mark.x, hintBox.x)
        val h = minOf(mark.y + mark.h, hintBox.y + hintBox.h) - maxOf(mark.y, hintBox.y)
        return maxOf(w, 0).toDouble() * maxOf(h, 0) / maxOf(mark.w * mark.h, 1)
    }
}

/** True inside or on the edge; in plain Kotlin so that a sheet owns no native memory. */
internal fun polygonHolds(
    polygon: List<Point>,
    x: Double,
    y: Double,
): Boolean {
    var inside = false
    for (i in polygon.indices) {
        val a = polygon[i]
        val b = polygon[(i + 1) % polygon.size]
        val cross = (b.x - a.x) * (y - a.y) - (b.y - a.y) * (x - a.x)
        val onEdge = cross == 0.0 && x >= minOf(a.x, b.x) && x <= maxOf(a.x, b.x) && y >= minOf(a.y, b.y) && y <= maxOf(a.y, b.y)
        if (onEdge) return true
        if ((a.y > y) != (b.y > y) && x < a.x + (y - a.y) * (b.x - a.x) / (b.y - a.y)) inside = !inside
    }
    return inside
}

private fun boxOf(points: List<Point>): Blob {
    val left = points.minOf { it.x }.toInt()
    val top = points.minOf { it.y }.toInt()
    return Blob(left, top, points.maxOf { it.x }.toInt() - left, points.maxOf { it.y }.toInt() - top, 0)
}

/** Boxes of coloured or dark pictures. */
private fun picturesOf(
    bgr: Mat,
    em: Double,
): List<Blob> =
    withMats { m ->
        val hulls = m.track(figureHulls(bgr, em / 40))
        val found = ArrayList<MatOfPoint>()
        Imgproc.findContours(hulls, found, m.mat(), Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)
        found.map { contour ->
            m.track(contour)
            val box = Imgproc.boundingRect(contour)
            Blob(box.x, box.y, box.width, box.height, box.area().toInt())
        }
    }

/** Reads [bgr]; [outline] is the hint polygon in its pixel coordinates. */
fun readSheet(
    bgr: Mat,
    outline: List<Point>,
): Sheet {
    val marks =
        withMats { m ->
            val gray = m.track(toGray(bgr))
            blobs(m.track(inkMask(gray))).filter { it.area > 4 }
        }
    val letters = glyphs(marks)
    val chains = LineLinker(letters).link(minLength = 3).map { line -> line.map { letters[it] } }
    val long = chains.filter { it.size >= 7 }.ifEmpty { chains }.flatten()
    val heights = long.ifEmpty { letters }.map { it.h.toDouble() }.toDoubleArray()
    val em = if (heights.isEmpty()) 20.0 else median(heights)
    val lineArt = marks.filter { it.w > 3 * em && it.h > 3 * em }
    val figures = picturesOf(bgr, em) + lineArt
    val print = Print(em, marks, letters, chains)
    val paint = paintOf(bgr, em)
    return Sheet(print, figures, paint, Hint(outline, boxOf(outline), bgr.cols(), bgr.rows()))
}
