// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.block

import com.yanlisdefteri.imaging.ops.resized
import com.yanlisdefteri.imaging.ops.withMats
import com.yanlisdefteri.imaging.text.Blob
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.abs

private const val CUT_ROWS = 3
private const val UNDER = 0.7
private const val SEARCH_EM = 4.0
private const val VALLEY = 6.0
private const val DEPTH = 0.3
private const val FOLD_LENGTH = 14
private const val SAMPLES = 24
private const val SOFT = 0.15
private const val UNEVEN = 0.07

/** The edge of a shadow or of the lit part of the page: it leaves the hint and cuts through the text or lies under it. */
internal fun isShade(
    sheet: Sheet,
    mark: Blob,
): Boolean {
    val hint = sheet.hintBox
    val past = maxOf(hint.x - mark.x, hint.y - mark.y, mark.x + mark.w - hint.x - hint.w, mark.y + mark.h - hint.y - hint.h)
    if (minOf(mark.w, mark.h) < 8 * sheet.em || past < 2 * sheet.em) return false
    val asked = sheet.letters.filter { sheet.inside(it) }
    return liesUnder(sheet, mark, asked) || cutsThrough(mark, asked, sheet.em)
}

private fun liesUnder(
    sheet: Sheet,
    mark: Blob,
    asked: List<Blob>,
): Boolean {
    val cut = mark.x <= 2 || mark.y <= 2 || mark.x + mark.w >= sheet.width - 2 || mark.y + mark.h >= sheet.height - 2
    return cut && asked.count { covers(mark, it) } > UNDER * asked.size
}

private fun cutsThrough(
    mark: Blob,
    asked: List<Blob>,
    em: Double,
): Boolean {
    val level = asked.filter { it.cy > mark.y && it.cy < mark.y + mark.h }
    return listOf(mark.x, mark.x + mark.w).any { edge ->
        val (before, after) = level.filter { abs(it.cx - edge) < 3 * em }.partition { it.cx < edge }
        // running text goes straight on past the edge, while print beside a box keeps its distance
        val cut = before.filter { mark -> after.any { abs(it.cy - mark.cy) < 0.5 * em && it.x - mark.x - mark.w < 0.8 * em } }
        grouped(cut, 0.5 * em) { it.cy }.size >= CUT_ROWS
    }
}

/** A fold runs along the whole question, unlike a tall narrow picture beside a few of its lines. */
internal fun partsPages(
    sheet: Sheet,
    fold: Blob,
): Boolean {
    val (left, right) = sheet.letters.filter { sheet.inside(it) }.partition { it.cx < fold.cx }
    val rows = (if (left.size > right.size) left else right).map { it.cy }.sorted()
    if (rows.isEmpty()) return false
    return fold.y <= rows[rows.size / 20] - sheet.em && fold.y + fold.h >= rows[rows.lastIndex - rows.size / 20] + sheet.em
}

/** Dark upright valleys, lighter on both sides: the fold between two pages of an open book, or something printed like it. */
internal fun foldsOf(
    gray: Mat,
    em: Double,
): List<Blob> =
    withMats { m ->
        val scale = minOf(1.0, SEARCH_EM / em)
        // at this size letters and rules are too thin to be as dark as the fold
        val small = m.track(resized(gray, scale))
        val unit = em * scale
        val floor = m.mat()
        // an even kernel would shift the edge of a dark picture into a valley of its own
        val across = 2.0 * (VALLEY * unit / 2).toInt() + 1
        Imgproc.morphologyEx(small, floor, Imgproc.MORPH_CLOSE, m.track(Mat.ones(Size(across, 1.0), CvType.CV_8U)))
        val drop = m.mat()
        Core.addWeighted(floor, 1 - DEPTH, small, -1.0, 0.0, drop)
        val valley = m.mat()
        Core.compare(drop, Scalar(0.0), valley, Core.CMP_GT)
        val upright = m.track(Mat.ones(Size(1.0, 3 * unit), CvType.CV_8U))
        Imgproc.morphologyEx(valley, valley, Imgproc.MORPH_OPEN, upright)
        val stats = m.mat()
        val count = Imgproc.connectedComponentsWithStats(valley, m.mat(), stats, m.mat())
        (1 until count)
            .map { part ->
                val (x, y) = List(2) { (stats.get(part, it)[0] / scale).toInt() }
                val (width, height) = List(2) { (stats.get(part, 2 + it)[0] / scale).toInt() }
                Blob(x, y, width, height, width * height)
            }.filter { it.h >= FOLD_LENGTH * em && it.h > 5 * it.w && isSoft(gray, it, em) }
    }

/** Paper bends into a fold and darkens little by little, more here and less there; print is sharp or keeps its tone. */
private fun isSoft(
    gray: Mat,
    valley: Blob,
    em: Double,
): Boolean {
    val reach = (2 * em).toInt()
    val left = maxOf(0, valley.x - reach)
    val right = minOf(gray.cols(), valley.x + valley.w + reach)
    val row = ByteArray(right - left)
    val across =
        (1 until SAMPLES).map { step ->
            gray.get((valley.y + valley.h * step / SAMPLES).coerceAtMost(gray.rows() - 1), left, row)
            List(row.size) { row[it].toInt() and 0xff }
        }
    val slopes =
        across.map { tones ->
            val deepest = tones.indices.minBy { tones[it] }
            maxOf(slopeOf(tones.take(deepest + 1).reversed()), slopeOf(tones.drop(deepest)))
        }
    val floor = across.map { it.min().toDouble() }
    val depth = across.maxOf { it.max() } - floor.min()
    // the tone alone also changes under a shadow, and its share of the lightest tone also changes on a tinted panel
    val uneven = spread(floor) >= UNEVEN * depth && spread(across.map { it.min().toDouble() / maxOf(1, it.max()) }) >= UNEVEN
    return uneven && slopes.sorted()[slopes.size / 2] >= SOFT * em
}

private fun spread(values: List<Double>): Double = values.sorted().let { it[it.size * 4 / 5] - it[it.size / 5] }

/** The shorter half of the way up from the dark: a rule with a tinted strip beside it is wide, but one half is a jump. */
private fun slopeOf(tones: List<Int>): Int {
    val dark = tones.first()
    val depth = tones.max() - dark
    val (low, middle, high) = listOf(0.25, 0.5, 0.8).map { part -> tones.indexOfFirst { it > dark + depth * part } }
    return minOf(middle - low, high - middle)
}
