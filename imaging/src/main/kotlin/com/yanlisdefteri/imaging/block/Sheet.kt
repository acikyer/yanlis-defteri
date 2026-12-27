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
import kotlin.math.hypot

// share of merged marks against single letters; sharp pages stay near 0.1, soft ones run past 0.4
private const val MERGED = 0.35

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
    val folds: List<Blob>,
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

    /** Clear of the hint edge by [margin]: pointed at beyond doubt. */
    fun deep(
        mark: Blob,
        margin: Double,
    ): Boolean = polygonDepth(hint.polygon, mark.cx, mark.cy) >= margin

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

/** Distance to the nearest edge, negative outside. */
private fun polygonDepth(
    polygon: List<Point>,
    x: Double,
    y: Double,
): Double {
    val nearest =
        polygon.indices.minOf { i ->
            val a = polygon[i]
            val b = polygon[(i + 1) % polygon.size]
            val length = (b.x - a.x) * (b.x - a.x) + (b.y - a.y) * (b.y - a.y)
            val along = ((x - a.x) * (b.x - a.x) + (y - a.y) * (b.y - a.y)) / maxOf(length, 1e-9)
            val t = along.coerceIn(0.0, 1.0)
            hypot(x - a.x - t * (b.x - a.x), y - a.y - t * (b.y - a.y))
        }
    return if (polygonHolds(polygon, x, y)) nearest else -nearest
}

private fun boxOf(points: List<Point>): Blob {
    val left = points.minOf { it.x }.toInt()
    val top = points.minOf { it.y }.toInt()
    return Blob(left, top, points.maxOf { it.x }.toInt() - left, points.maxOf { it.y }.toInt() - top, 0)
}

private fun chainsOf(letters: List<Blob>): List<List<Blob>> =
    LineLinker(letters).link(minLength = 3).map { line -> line.map { letters[it] } }

/** Words of a soft photo, whose letters run together into one mark too wide for a glyph. */
private fun wordsOf(
    marks: List<Blob>,
    single: List<Blob>,
    em: Double,
): List<Blob> {
    val taken = single.toHashSet()
    val wide =
        marks.filter {
            val fill = it.area.toDouble() / (it.w * it.h)
            val sized = it.h > 0.6 * em && it.h < 2 * em && it.w > 2 * it.h && it.w < 16 * em
            sized && it !in taken && fill > 0.18 && fill < 0.95
        }
    // in a sharp photo the letters stand apart, so the few wide marks are shadow and pen, not words
    val soft = wide.sumOf { it.w } > MERGED * single.sumOf { it.w }
    return if (soft) wide else emptyList()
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
    val gray = toGray(bgr)
    return try {
        readSheet(bgr, gray, outline)
    } finally {
        gray.release()
    }
}

private fun readSheet(
    bgr: Mat,
    gray: Mat,
    outline: List<Point>,
): Sheet {
    val marks = withMats { m -> blobs(m.track(inkMask(gray))).filter { it.area > 4 } }
    val single = glyphs(marks)
    val first = chainsOf(single)
    val long = first.filter { it.size >= 7 }.ifEmpty { first }.flatten()
    val heights = long.ifEmpty { single }.map { it.h.toDouble() }.toDoubleArray()
    val em = if (heights.isEmpty()) 20.0 else median(heights)
    val words = wordsOf(marks, single, em)
    val letters = single + words
    val chains = if (words.isEmpty()) first else chainsOf(letters)
    val lineArt = marks.filter { it.w > 3 * em && it.h > 3 * em }
    val figures = picturesOf(bgr, em) + lineArt
    val print = Print(em, marks, letters, chains)
    val paint = paintOf(bgr, em)
    return Sheet(print, figures, paint, Hint(outline, boxOf(outline), bgr.cols(), bgr.rows()), foldsOf(gray, em))
}
