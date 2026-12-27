// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.quality

import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.imaging.ops.Mats
import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.median
import com.yanlisdefteri.imaging.ops.percentile
import com.yanlisdefteri.imaging.ops.resized
import com.yanlisdefteri.imaging.ops.withMats
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.MatOfInt
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

private const val SIDE = 1500.0
private const val WHITE_PAGE = 235
private const val SATURATED = 250.0
private const val SMALLEST = 0.004

// a letter is faint when its darkest point is this much closer to the paper than usual on the page
private const val FAINT_STEP = 0.25
private const val FAINT_COUNT = 3
private const val FAINT_SHARE = 0.12
private const val INK_STEP = 15.0

// light fades print more towards its centre; a row this even is just printed in a pale colour
private const val EVEN_ROW = 0.15

// a reflection is a round spot inside the frame; lit paper follows the sheet and reaches its edges
private const val SOLID = 0.93
private const val LONGEST = 2.5
private val ROUND_FILL = 0.68..0.88
private const val SURROUND = 245

internal class Glare(
    val box: NormRect?,
    val share: Double,
)

internal class Letter(
    val centre: Point,
    val height: Int,
    val darkness: Double,
)

internal class Spot(
    val box: Rect,
    val share: Double,
    val outline: MatOfPoint,
    val hull: MatOfPoint2f,
)

/** Letter sized dark marks, each with its darkest point as a share of the paper around it. */
private fun lettersOf(
    gray: Mat,
    m: Mats,
): List<Letter> {
    val paper = m.mat()
    Imgproc.morphologyEx(gray, paper, Imgproc.MORPH_CLOSE, m.track(Mat.ones(15, 15, gray.type())))
    val ink = m.mat()
    Core.subtract(paper, gray, ink)
    Imgproc.threshold(ink, ink, INK_STEP, 255.0, Imgproc.THRESH_BINARY)
    val labels = m.mat()
    val stats = m.mat()
    val centres = m.mat()
    val count = Imgproc.connectedComponentsWithStats(ink, labels, stats, centres, 8)
    val label = IntArray(gray.total().toInt())
    labels.get(0, 0, label)
    val table = IntArray(count * 5)
    stats.get(0, 0, table)
    val middle = DoubleArray(count * 2)
    centres.get(0, 0, middle)
    val values = gray.bytes()
    val around = paper.bytes()
    val darkest = DoubleArray(count) { 1.0 }
    for (i in label.indices) {
        val ratio = (values[i].toInt() and 0xff).toDouble() / maxOf(1, around[i].toInt() and 0xff)
        if (ratio < darkest[label[i]]) darkest[label[i]] = ratio
    }
    return (1 until count)
        .filter { table[it * 5 + 4] > 12 && table[it * 5 + 3] in 6..59 && table[it * 5 + 2] < 150 }
        .map { Letter(Point(middle[it * 2], middle[it * 2 + 1]), table[it * 5 + 3], darkest[it]) }
}

private fun spotsOf(
    hot: Mat,
    m: Mats,
): List<Spot> {
    val labels = m.mat()
    val stats = m.mat()
    val count = Imgproc.connectedComponentsWithStats(hot, labels, stats, m.mat(), 8)
    val table = IntArray(count * 5)
    stats.get(0, 0, table)
    return (1 until count).filter { table[it * 5 + 4] >= SMALLEST * hot.total() }.map { i ->
        val contours = ArrayList<MatOfPoint>()
        withMats { own ->
            val mask = own.mat()
            Core.compare(labels, Scalar(i.toDouble()), mask, Core.CMP_EQ)
            Imgproc.findContours(mask, contours, own.mat(), Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)
        }
        contours.forEach { m.track(it) }
        val outline = contours.maxBy { Imgproc.contourArea(it) }
        val indices = m.track(MatOfInt())
        Imgproc.convexHull(outline, indices)
        val points = outline.toArray()
        val hull = m.track(MatOfPoint2f().apply { fromList(indices.toArray().map { points[it] }) })
        val box = Rect(table[i * 5], table[i * 5 + 1], table[i * 5 + 2], table[i * 5 + 3])
        Spot(box, table[i * 5 + 4].toDouble() / hot.total(), outline, hull)
    }
}

/** The letters of each text row, top row first. */
private fun rowsOf(letters: List<Letter>): List<List<Letter>> {
    val rows = ArrayList<MutableList<Letter>>()
    var last = 0.0
    for (letter in letters.sortedBy { it.centre.y }) {
        if (rows.isEmpty() || letter.centre.y - last > letter.height / 2.0) rows.add(ArrayList())
        rows.last().add(letter)
        last = letter.centre.y
    }
    return rows
}

/** How many of the faint letters sit in rows whose paleness changes along the way. */
private fun unevenlyFaint(faint: List<Letter>): Int =
    rowsOf(faint)
        .filter { row ->
            val values = row.map { it.darkness }.sorted()
            values[values.size * 9 / 10] - values[values.size / 10] > EVEN_ROW
        }.sumOf { it.size }

/** Print inside the spot has turned grey, so light is swallowing it. */
private fun washesPrint(
    spot: Spot,
    letters: List<Letter>,
    usual: Double,
): Boolean {
    val inside = letters.filter { Imgproc.pointPolygonTest(spot.hull, it.centre, false) >= 0 }
    val faint = unevenlyFaint(inside.filter { it.darkness > usual + FAINT_STEP })
    return faint >= FAINT_COUNT && faint >= FAINT_SHARE * inside.size
}

internal fun tightSize(
    spot: Spot,
    m: Mats,
): Size = Imgproc.minAreaRect(m.track(MatOfPoint2f().apply { fromList(spot.outline.toList()) })).size

internal fun Size.lengthwise(): Double = maxOf(width, height) / maxOf(1.0, minOf(width, height))

/** A compact round spot brighter than the paper around it, even when no print is left to judge. */
private fun isReflection(
    spot: Spot,
    gray: Mat,
    hot: Mat,
    m: Mats,
): Boolean {
    val box = spot.box
    val inFrame = box.x > 2 && box.y > 2 && box.x + box.width < gray.cols() - 2 && box.y + box.height < gray.rows() - 2
    val tight = tightSize(spot, m)
    val long = tight.lengthwise()
    val solid = Imgproc.contourArea(spot.outline) / maxOf(1.0, Imgproc.contourArea(spot.hull))
    val fill = spot.share * gray.total() / maxOf(1.0, tight.area())
    val round = long <= LONGEST && solid >= SOLID && fill in ROUND_FILL
    if (!inFrame || !round) return false
    val reach = maxOf(8, (0.3 * Math.sqrt(spot.share * gray.total())).toInt())
    val x = maxOf(0, box.x - reach)
    val y = maxOf(0, box.y - reach)
    val wide = Rect(x, y, minOf(gray.cols(), box.x + box.width + reach) - x, minOf(gray.rows(), box.y + box.height + reach) - y)
    val values = m.track(gray.submat(wide)).bytes()
    val lit = m.track(hot.submat(wide)).bytes()
    val around = values.filterIndexed { i, _ -> lit[i].toInt() == 0 }.toByteArray()
    return around.isNotEmpty() && percentile(around, 0.75) <= SURROUND
}

/** Saturated spots that hurt the page; bright paper with readable print does not count. */
internal fun glareOf(
    image: Mat,
    medianLevel: Int,
): Glare =
    withMats { m ->
        if (medianLevel >= WHITE_PAGE) return@withMats Glare(null, 0.0)
        val gray = m.track(resized(image, minOf(1.0, SIDE / maxOf(image.cols(), image.rows()))))
        val hot = m.mat()
        Imgproc.threshold(gray, hot, SATURATED, 255.0, Imgproc.THRESH_BINARY)
        Imgproc.morphologyEx(hot, hot, Imgproc.MORPH_OPEN, m.track(Mat.ones(5, 5, gray.type())))
        val spots = spotsOf(hot, m)
        if (spots.isEmpty()) return@withMats Glare(null, 0.0)
        val letters = lettersOf(gray, m)
        val usual = median(DoubleArray(letters.size) { letters[it].darkness })
        val harmful =
            spots.filter {
                washesPrint(it, letters, usual) || isReflection(it, gray, hot, m) || erasesPrint(it, letters, gray, hot, m)
            }
        val largest = harmful.maxByOrNull { it.share } ?: return@withMats Glare(null, 0.0)
        val box = largest.box
        val w = gray.cols().toDouble()
        val h = gray.rows().toDouble()
        val norm = NormRect(box.x / w, box.y / h, (box.x + box.width) / w, (box.y + box.height) / h)
        Glare(norm, harmful.sumOf { it.share })
    }
