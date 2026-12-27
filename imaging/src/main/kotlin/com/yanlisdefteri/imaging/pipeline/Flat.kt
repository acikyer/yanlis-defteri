// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.pipeline

import com.yanlisdefteri.imaging.ops.median
import com.yanlisdefteri.imaging.ops.quantile
import com.yanlisdefteri.imaging.ops.toGray
import com.yanlisdefteri.imaging.ops.withMats
import com.yanlisdefteri.imaging.page.PageSolution
import com.yanlisdefteri.imaging.page.PageWindow
import com.yanlisdefteri.imaging.page.pageBox
import com.yanlisdefteri.imaging.page.renderPage
import com.yanlisdefteri.imaging.solve.polyfit
import com.yanlisdefteri.imaging.text.Blob
import com.yanlisdefteri.imaging.text.LineLinker
import com.yanlisdefteri.imaging.text.baseline
import com.yanlisdefteri.imaging.text.glyphsOf
import com.yanlisdefteri.imaging.text.medianHeight
import com.yanlisdefteri.imaging.text.mergeLines
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.Point
import org.opencv.core.Rect
import kotlin.math.abs
import kotlin.math.atan

private const val TARGET_HEIGHT = 34.0
private const val MAX_UPSCALE = 1.4
private const val MAX_PIXELS = 4_500_000.0
private const val DEFAULT_HEIGHT = 24.0
private const val MAX_DESKEW = 30.0

/** Geometry-corrected crop before cleaning; [outline] is the crop polygon when the page was bent flat. */
class Flat(
    val image: Mat,
    val outline: MatOfPoint?,
    val sourceScale: Double,
    val flattened: Boolean,
    // where the question's own ink is, when the crop was chosen from the content
    val kept: List<Rect> = emptyList(),
)

class TextStats(
    val height: Double,
    // the x-height, steady enough to report; the pipeline's thresholds are tuned to [height]
    val printed: Double,
    val lineCount: Int,
    val slopes: DoubleArray,
)

/** Capitals and ascenders can outnumber the x-height in serif print, which would flip a plain median. */
private fun xHeight(heights: DoubleArray): Double {
    if (heights.isEmpty()) return DEFAULT_HEIGHT
    val low = quantile(heights, 0.3)
    return heights.filter { it >= 0.85 * low && it <= 1.15 * low }.average()
}

/** Median glyph height and the straight-line angle (degrees) of every long text line. */
fun textStats(image: Mat): TextStats {
    val gray = toGray(image)
    val glyphs: List<Blob> = glyphsOf(gray)
    gray.release()
    val lines = LineLinker(glyphs).link()
    if (lines.isEmpty()) {
        val heights = glyphs.map { it.h.toDouble() }.toDoubleArray()
        val typical = if (heights.isEmpty()) DEFAULT_HEIGHT else median(heights)
        return TextStats(typical, xHeight(heights), 0, DoubleArray(0))
    }
    val height = medianHeight(glyphs, lines)
    val slopes =
        mergeLines(glyphs, lines, height)
            .mapNotNull { line ->
                baseline(glyphs, line)?.takeIf { it.span > 8 * height }?.let { polyfit(it.x, it.y, 1) }
            }.map { Math.toDegrees(atan(it[1])) }
    val inLines = lines.flatMap { line -> line.map { glyphs[it].h.toDouble() } }.toDoubleArray()
    return TextStats(height, xHeight(inLines), lines.size, slopes.toDoubleArray())
}

fun tiltOf(stats: TextStats): Double = quantile(DoubleArray(stats.slopes.size) { abs(stats.slopes[it]) }, 0.95)

fun upscaleFor(
    sourceHeight: Double,
    pixels: Double,
): Double {
    val wanted = (TARGET_HEIGHT / sourceHeight).coerceIn(1.0, MAX_UPSCALE)
    return minOf(wanted, fitScale(pixels))
}

/** The largest scale at which [pixels] still fit the output limit. */
fun fitScale(pixels: Double): Double = Math.sqrt(MAX_PIXELS / maxOf(pixels, 1.0))

/** Bends the area inside [outline] flat with the page model; null when the result would be implausible. */
fun flattenCrop(
    bgr: Mat,
    crop: Rect,
    outline: DoubleArray,
    solution: PageSolution,
    sourceHeight: Double,
): Flat? {
    val pose = solution.pose()
    val box = pageBox(pose, outline)
    val rawWidth = (box[2] - box[0]) * solution.unitScale
    val rawHeight = (box[3] - box[1]) * solution.unitScale
    val plausible = rawWidth / crop.width in 0.6..1.7 && rawHeight / crop.height in 0.6..1.7
    if (!plausible || !rawWidth.isFinite() || !rawHeight.isFinite()) return null
    val upscale = upscaleFor(sourceHeight, rawWidth * rawHeight)
    val scale = solution.unitScale * upscale
    val width = ((box[2] - box[0]) * scale).toInt().coerceAtLeast(8)
    val height = ((box[3] - box[1]) * scale).toInt().coerceAtLeast(8)
    val window = PageWindow(box[0], box[1], width, height, scale)
    val page = DoubleArray(3)
    val points =
        Array(outline.size / 2) {
            pose.inverse(outline[2 * it], outline[2 * it + 1], page)
            Point((page[0] - box[0]) * scale, (page[1] - box[1]) * scale)
        }
    val polygon = MatOfPoint()
    polygon.fromList(points.asList())
    return Flat(renderPage(bgr, pose, window), polygon, upscale, true)
}

/** Fallback without bending: the plain crop, rotated so text lines are level. */
fun deskewCrop(
    bgr: Mat,
    crop: Rect,
): Flat =
    withMats { m ->
        val view = m.track(bgr.submat(crop))
        val stats = textStats(view)
        val angle = if (stats.slopes.size >= 2) median(stats.slopes) else 0.0
        val upscale = upscaleFor(stats.height, crop.area())
        val sized =
            m.track(
                com.yanlisdefteri.imaging.ops
                    .resized(view, upscale),
            )
        if (abs(angle) !in 0.15..MAX_DESKEW) return@withMats Flat(sized.clone(), null, upscale, false)
        // the corners repeat the paper so the background estimate stays true; they are cleared after cleaning
        val out = rotated(sized, angle, Core.BORDER_REPLICATE)
        val outline = MatOfPoint()
        outline.fromList(rotatedPoints(sized.cols(), sized.rows(), angle, cornersOf(sized.cols(), sized.rows())))
        Flat(out, outline, upscale, false)
    }

fun cornersOf(
    width: Int,
    height: Int,
): List<Point> =
    listOf(
        Point(0.0, 0.0),
        Point(width.toDouble(), 0.0),
        Point(width.toDouble(), height.toDouble()),
        Point(0.0, height.toDouble()),
    )
