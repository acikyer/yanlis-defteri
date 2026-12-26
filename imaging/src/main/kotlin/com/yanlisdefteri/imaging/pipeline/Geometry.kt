// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.pipeline

import com.yanlisdefteri.core.edit.NormPoint
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.imaging.ops.releaseOnFailure
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.abs
import kotlin.math.hypot

fun pixelRect(
    crop: NormRect?,
    width: Int,
    height: Int,
): Rect {
    if (crop == null) return Rect(0, 0, width, height)
    val left = (minOf(crop.left, crop.right).coerceIn(0.0, 1.0) * width).toInt().coerceAtMost(width - 1)
    val top = (minOf(crop.top, crop.bottom).coerceIn(0.0, 1.0) * height).toInt().coerceAtMost(height - 1)
    val right = Math.ceil(maxOf(crop.left, crop.right).coerceIn(0.0, 1.0) * width).toInt()
    val bottom = Math.ceil(maxOf(crop.top, crop.bottom).coerceIn(0.0, 1.0) * height).toInt()
    return Rect(left, top, (right - left).coerceIn(1, width - left), (bottom - top).coerceIn(1, height - top))
}

fun grown(
    rect: Rect,
    horizontal: Double,
    vertical: Double,
    width: Int,
    height: Int,
): Rect {
    val left = maxOf(0, rect.x - (rect.width * horizontal).toInt())
    val top = maxOf(0, rect.y - (rect.height * vertical).toInt())
    val right = minOf(width, rect.x + rect.width + (rect.width * horizontal).toInt())
    val bottom = minOf(height, rect.y + rect.height + (rect.height * vertical).toInt())
    return Rect(left, top, right - left, bottom - top)
}

/** Top left, top right, bottom right, bottom left; null when the four points are not a usable quad. */
fun orderedCorners(
    corners: List<NormPoint>,
    width: Int,
    height: Int,
): List<Point>? {
    if (corners.size != 4 || corners.any { !it.x.isFinite() || !it.y.isFinite() }) return null
    val points = corners.map { Point(it.x.coerceIn(0.0, 1.0) * width, it.y.coerceIn(0.0, 1.0) * height) }
    val cx = points.sumOf { it.x } / 4
    val cy = points.sumOf { it.y } / 4
    val around = points.sortedBy { Math.atan2(it.y - cy, it.x - cx) }
    val first = around.indices.minBy { around[it].x + around[it].y }
    val ordered = List(4) { around[(first + it) % 4] }
    val contour = MatOfPoint()
    contour.fromList(ordered)
    val convex = Imgproc.isContourConvex(contour)
    val area = abs(Imgproc.contourArea(contour))
    contour.release()
    return ordered.takeIf { convex && area > 0.01 * width * height }
}

/** The perspective correction of four ordered corners; [scale] is output pixels per source pixel. */
class Warp(
    private val matrix: Mat,
    val size: Size,
    val scale: Double,
) {
    fun render(source: Mat): Mat {
        val out = Mat()
        out.releaseOnFailure {
            Imgproc.warpPerspective(source, out, matrix, size, Imgproc.INTER_CUBIC, Core.BORDER_REPLICATE)
        }
        return out
    }

    fun map(points: List<Point>): List<Point> {
        val m = DoubleArray(9) { matrix.get(it / 3, it % 3)[0] }
        return points.map {
            val w = m[6] * it.x + m[7] * it.y + m[8]
            Point((m[0] * it.x + m[1] * it.y + m[2]) / w, (m[3] * it.x + m[4] * it.y + m[5]) / w)
        }
    }

    fun release() = matrix.release()
}

/** Builds the correction, shrunk when the quad would exceed the output limit; release it after use. */
fun warpOf(corners: List<Point>): Warp {
    fun side(
        a: Int,
        b: Int,
    ) = hypot(corners[a].x - corners[b].x, corners[a].y - corners[b].y)
    val across = maxOf(side(0, 1), side(3, 2)).coerceAtLeast(8.0)
    val down = maxOf(side(0, 3), side(1, 2)).coerceAtLeast(8.0)
    val scale = minOf(1.0, fitScale(across * down))
    val width = across * scale
    val height = down * scale
    val from = MatOfPoint2f()
    from.fromList(corners)
    val to = MatOfPoint2f(Point(0.0, 0.0), Point(width, 0.0), Point(width, height), Point(0.0, height))
    val matrix = Imgproc.getPerspectiveTransform(from, to)
    from.release()
    to.release()
    return Warp(matrix, Size(width, height), scale)
}

private fun rotationFor(
    width: Int,
    height: Int,
    degrees: Double,
): Pair<Mat, Size> {
    val center = Point(width / 2.0, height / 2.0)
    val matrix = Imgproc.getRotationMatrix2D(center, degrees, 1.0)
    val cos = abs(matrix.get(0, 0)[0])
    val sin = abs(matrix.get(0, 1)[0])
    val size = Size(width * cos + height * sin, width * sin + height * cos)
    matrix.put(0, 2, matrix.get(0, 2)[0] + size.width / 2 - center.x)
    matrix.put(1, 2, matrix.get(1, 2)[0] + size.height / 2 - center.y)
    return matrix to size
}

/** Rotates counter-clockwise by [degrees] on a canvas that keeps every pixel; caller owns the result. */
fun rotated(
    source: Mat,
    degrees: Double,
    border: Int = Core.BORDER_CONSTANT,
): Mat {
    val (matrix, size) = rotationFor(source.cols(), source.rows(), degrees)
    val out = Mat()
    Imgproc.warpAffine(source, out, matrix, size, Imgproc.INTER_CUBIC, border, Scalar(255.0, 255.0, 255.0))
    matrix.release()
    return out
}

/** Where [points] of a [width] x [height] image land after [rotated]. */
fun rotatedPoints(
    width: Int,
    height: Int,
    degrees: Double,
    points: List<Point>,
): List<Point> {
    val (matrix, _) = rotationFor(width, height, degrees)
    val m = DoubleArray(6) { matrix.get(it / 3, it % 3)[0] }
    matrix.release()
    return points.map { Point(m[0] * it.x + m[1] * it.y + m[2], m[3] * it.x + m[4] * it.y + m[5]) }
}

/** The part of the [rect] that lies inside the convex [quad]; the quad when they do not meet. */
fun within(
    quad: List<Point>,
    rect: Rect,
): List<Point> {
    val first = MatOfPoint2f().apply { fromList(quad) }
    val second = MatOfPoint2f().apply { fromList(cornersOf(rect)) }
    val out = Mat()
    val area = Imgproc.intersectConvexConvex(first, second, out)
    val shared = if (area > 1) List(out.rows()) { Point(out.get(it, 0)[0], out.get(it, 0)[1]) } else quad
    first.release()
    second.release()
    out.release()
    return shared
}

/** Points along the edges of a polygon, as interleaved x, y. */
fun outlineOfPolygon(corners: List<Point>): DoubleArray {
    val steps = 32
    val out = DoubleArray(steps * corners.size * 2)
    for (side in corners.indices) {
        val from = corners[side]
        val to = corners[(side + 1) % corners.size]
        for (i in 0 until steps) {
            val t = i / steps.toDouble()
            out[(side * steps + i) * 2] = from.x + (to.x - from.x) * t
            out[(side * steps + i) * 2 + 1] = from.y + (to.y - from.y) * t
        }
    }
    return out
}

fun boundsOf(
    corners: List<Point>,
    width: Int,
    height: Int,
): Rect {
    val left = corners.minOf { it.x }.toInt().coerceIn(0, width - 1)
    val top = corners.minOf { it.y }.toInt().coerceIn(0, height - 1)
    val right = corners.maxOf { it.x }.toInt().coerceIn(left + 1, width)
    val bottom = corners.maxOf { it.y }.toInt().coerceIn(top + 1, height)
    return Rect(left, top, right - left, bottom - top)
}
