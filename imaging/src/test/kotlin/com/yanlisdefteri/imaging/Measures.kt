package com.yanlisdefteri.imaging

import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.percentile
import com.yanlisdefteri.imaging.ops.toGray
import com.yanlisdefteri.imaging.solve.polyfit
import com.yanlisdefteri.imaging.solve.polyval
import com.yanlisdefteri.imaging.text.LineLinker
import com.yanlisdefteri.imaging.text.baseline
import com.yanlisdefteri.imaging.text.glyphsOf
import com.yanlisdefteri.imaging.text.medianHeight
import com.yanlisdefteri.imaging.text.mergeLines
import org.opencv.core.Mat
import kotlin.math.abs
import kotlin.math.atan

/** Tilt and bend (both in degrees) of every long text line. */
fun lineErrors(image: Mat): List<Pair<Double, Double>> {
    val gray = toGray(image)
    val glyphs = glyphsOf(gray)
    gray.release()
    val lines = LineLinker(glyphs).link()
    val height = medianHeight(glyphs, lines)
    return mergeLines(glyphs, lines, height).mapNotNull { line ->
        val base = baseline(glyphs, line)?.takeIf { it.span > 10 * height } ?: return@mapNotNull null
        val straight = requireNotNull(polyfit(base.x, base.y, 1))
        val worst = base.x.indices.maxOf { abs(base.fitted[it] - polyval(straight, base.x[it])) }
        abs(Math.toDegrees(atan(straight[1]))) to Math.toDegrees(atan(2 * worst / base.span))
    }
}

/** Ink blobs of at least [minArea] pixels, a count that is independent of the pipeline's own filters. */
fun inkCount(
    image: Mat,
    minArea: Int = 6,
): Int {
    val gray = toGray(image)
    val ink = Mat()
    org.opencv.imgproc.Imgproc
        .threshold(gray, ink, 150.0, 255.0, org.opencv.imgproc.Imgproc.THRESH_BINARY_INV)
    val count =
        com.yanlisdefteri.imaging.text
            .blobs(ink)
            .count { it.area >= minArea }
    gray.release()
    ink.release()
    return count
}

fun paperLevel(image: Mat): Int {
    val gray = toGray(image)
    val level = percentile(gray.bytes(), 0.75)
    gray.release()
    return level
}

/** Pixels whose channels differ by more than 60, restricted to a hue test. */
fun countPixels(
    image: Mat,
    match: (b: Int, g: Int, r: Int) -> Boolean,
): Int {
    if (image.channels() != 3) return 0
    val data = image.bytes()
    return (0 until data.size / 3).count {
        match(data[3 * it].toInt() and 0xff, data[3 * it + 1].toInt() and 0xff, data[3 * it + 2].toInt() and 0xff)
    }
}

fun bluePixels(image: Mat): Int = countPixels(image) { b, g, r -> b - r > 60 && b - g > 40 }

fun redPixels(image: Mat): Int = countPixels(image) { b, g, r -> r - b > 60 && r - g > 60 }

/** Width of everything printed, from the leftmost to the rightmost mark. */
fun inkWidth(image: Mat): Int {
    val gray = toGray(image)
    val ink = Mat()
    org.opencv.imgproc.Imgproc
        .threshold(gray, ink, 150.0, 255.0, org.opencv.imgproc.Imgproc.THRESH_BINARY_INV)
    val width =
        org.opencv.imgproc.Imgproc
            .boundingRect(ink)
            .width
    gray.release()
    ink.release()
    return width
}
