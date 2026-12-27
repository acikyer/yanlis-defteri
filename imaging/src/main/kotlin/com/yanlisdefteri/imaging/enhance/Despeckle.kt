// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.enhance

import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.matOfBytes
import com.yanlisdefteri.imaging.ops.toGray
import com.yanlisdefteri.imaging.ops.withMats
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.hypot

private const val PRINTED = 190
private const val SOLID = 100
private const val LONG_ROW = 8

// on paper brought to the white level, a printed dot is darker than this at its centre even in a soft photo
private const val DOT = 105

private class Specks(
    val labels: IntArray,
    val kill: BooleanArray,
    val big: ByteArray,
)

private fun classify(
    labels: IntArray,
    areas: IntArray,
    gray: ByteArray,
    near: ByteArray?,
    limits: IntArray,
    rows: Set<Int> = emptySet(),
): Specks {
    val (bigArea, tinyArea) = limits
    val darkest = IntArray(areas.size) { 255 }
    val close = BooleanArray(areas.size)
    for (i in labels.indices) {
        val id = labels[i]
        if (id == 0) continue
        darkest[id] = minOf(darkest[id], gray[i].toInt() and 0xff)
        if (near != null && near[i].toInt() != 0) close[id] = true
    }
    val kill =
        BooleanArray(areas.size) {
            it > 0 && it !in rows && areas[it] < bigArea && (!close[it] || areas[it] < tinyArea || darkest[it] > 150)
        }
    val big = ByteArray(labels.size) { if (labels[it] > 0 && areas[labels[it]] >= bigArea) -1 else 0 }
    return Specks(labels, kill, big)
}

private fun darkestOf(
    labels: IntArray,
    count: Int,
    gray: ByteArray,
): IntArray {
    val out = IntArray(count) { 255 }
    for (i in labels.indices) out[labels[i]] = minOf(out[labels[i]], gray[i].toInt() and 0xff)
    return out
}

private fun printedSpecks(
    labels: IntArray,
    areas: IntArray,
    gray: ByteArray,
    centres: DoubleArray,
    limits: IntArray,
): List<Mark> {
    val (bigArea, tinyArea) = limits
    val darkest = darkestOf(labels, areas.size, gray)
    return (1 until areas.size)
        .filter { areas[it] < bigArea && areas[it] >= tinyArea && darkest[it] <= PRINTED }
        .map { Mark(it, centres[2 * it], centres[2 * it + 1], areas[it], darkest[it] <= SOLID) }
}

/** Rows of [marks] that are long, dark or [beside] print; a few soft specks in line are the other side showing through. */
private fun settled(
    marks: List<Mark>,
    rows: Set<Int>,
    textHeight: Double,
    dark: (Mark) -> Boolean,
    beside: (Mark) -> Boolean,
): Set<Int> {
    val left = marks.filter { it.id in rows }.toMutableList()
    val found = HashSet<Int>()
    while (left.isNotEmpty()) {
        val row = arrayListOf(left.removeAt(left.lastIndex))
        var at = 0
        while (at < row.size) {
            val mark = row[at++]
            val (linked, rest) = left.partition { hypot(it.x - mark.x, it.y - mark.y) <= 2 * textHeight }
            row.addAll(linked)
            left.clear()
            left.addAll(rest)
        }
        if (row.size >= LONG_ROW || 2 * row.count(dark) >= row.size || row.any(beside)) row.mapTo(found) { it.id }
    }
    return found
}

/** Whitens isolated, tiny or faint dots of [image], cleaned from [source]; dots and commas beside glyphs stay. */
fun despeckle(
    image: Mat,
    figures: Mat,
    textHeight: Double,
    source: Mat = image,
) = withMats { m ->
    val gray = m.track(toGray(image))
    val ink = m.mat()
    Imgproc.threshold(gray, ink, 214.0, 255.0, Imgproc.THRESH_BINARY_INV)
    val labelMat = m.mat()
    val stats = m.mat()
    val centreMat = m.mat()
    val count = Imgproc.connectedComponentsWithStats(ink, labelMat, stats, centreMat, 8)
    val centres = DoubleArray(count * 2)
    centreMat.get(0, 0, centres)
    val labels = IntArray(labelMat.total().toInt())
    labelMat.get(0, 0, labels)
    val table = IntArray(count * 5)
    stats.get(0, 0, table)
    val areas = IntArray(count) { table[it * 5 + 4] }
    val unit = textHeight / 40
    val limits = intArrayOf(maxOf(8, (170 * unit * unit).toInt()), maxOf(3, (16 * unit * unit).toInt()))
    val values = gray.bytes()
    val seeds = classify(labels, areas, values, null, limits)
    val bigMat = m.track(matOfBytes(gray.rows(), gray.cols(), 1, seeds.big))
    val near = m.mat()
    val reach = m.track(Mat.ones(Size(maxOf(3.0, 121 * unit), maxOf(3.0, 61 * unit)), CvType.CV_8U))
    Imgproc.dilate(bigMat, near, reach)
    val beside = near.bytes()
    val dots = printedSpecks(labels, areas, values, centres, limits)
    val depth = darkestOf(labels, count, m.track(toGray(source)).bytes())
    val even = evenRows(dots, 2 * textHeight)
    val rows =
        settled(
            dots,
            even,
            textHeight,
            { depth[it.id] <= DOT },
        ) { beside[it.y.toInt() * gray.cols() + it.x.toInt()].toInt() != 0 }
    val specks = classify(labels, areas, values, beside, limits, rows)
    val doomed = ByteArray(labels.size) { if (specks.kill[labels[it]]) -1 else 0 }
    val doomedMat = m.track(matOfBytes(gray.rows(), gray.cols(), 1, doomed))
    val margin = maxOf(3, (7 * unit).toInt())
    Imgproc.dilate(doomedMat, doomedMat, m.track(Mat.ones(margin, margin, CvType.CV_8U)))
    Imgproc.dilate(bigMat, bigMat, m.track(Mat.ones(3, 3, CvType.CV_8U)))
    val wipe = doomedMat.bytes()
    val guard = bigMat.bytes()
    val picture = figures.bytes()
    val pixels = image.bytes()
    val channels = image.channels()
    for (i in wipe.indices) {
        if (wipe[i].toInt() != 0 && guard[i].toInt() == 0 && picture[i].toInt() == 0) {
            for (c in 0 until channels) pixels[i * channels + c] = -1
        }
    }
    image.put(0, 0, pixels)
}
