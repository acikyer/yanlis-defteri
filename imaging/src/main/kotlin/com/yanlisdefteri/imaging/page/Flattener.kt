// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.page

import com.yanlisdefteri.imaging.ops.median
import com.yanlisdefteri.imaging.ops.resized
import com.yanlisdefteri.imaging.text.Baseline
import com.yanlisdefteri.imaging.text.LineLinker
import com.yanlisdefteri.imaging.text.baseline
import com.yanlisdefteri.imaging.text.glyphsOf
import com.yanlisdefteri.imaging.text.medianHeight
import com.yanlisdefteri.imaging.text.mergeLines
import org.opencv.core.Mat
import org.opencv.core.Rect
import kotlin.math.sqrt

private const val CURL_TERMS = 4
private const val PASSES = 2
private const val MIN_ROWS = 4
private const val MIN_POINTS = 40
private const val SMALL_PRINT_ZOOM = 2.0
private const val SMALL_PRINT = 18.0

// keeps the magnified copy within what a phone can spare
private const val MAX_ZOOMED_PIXELS = 12e6

/** A trusted page model of one photo region; [unitScale] is source pixels per page unit. */
class PageSolution(
    val model: PageModel,
    val params: DoubleArray,
    val unitScale: Double,
    val region: Rect,
    private val from: Double,
    private val to: Double,
) {
    fun pose(): PageModel.Pose = model.Pose(params, from, to)
}

private fun rowsOf(
    baselines: List<Baseline>,
    map: (Double, Double, DoubleArray) -> Unit,
): List<Row> =
    baselines.map { line ->
        val points = DoubleArray(line.x.size * 2)
        val out = DoubleArray(2)
        for (i in line.x.indices) {
            map(line.x[i], line.y[i], out)
            points[2 * i] = out[0]
            points[2 * i + 1] = out[1]
        }
        Row(points)
    }

private class PhotoLines(
    val rows: List<Row>,
    // median letter height in photo pixels
    val height: Double,
)

/** Text lines of the photo region, found on a copy magnified [zoom] times and given in photo pixels. */
private fun photoRows(
    gray: Mat,
    region: Rect,
    zoom: Double,
): PhotoLines {
    val view = gray.submat(region)
    // unmagnified, the view itself is read so that the filters still see past the region's edges
    val sized = if (zoom > 1) resized(view, zoom) else view
    val found = glyphsOf(sized)
    if (sized !== view) sized.release()
    view.release()
    val baselines = LineLinker(found).link().mapNotNull { baseline(found, it) }
    val rows =
        rowsOf(baselines) { x, y, out ->
            out[0] = region.x + x / zoom
            out[1] = region.y + y / zoom
        }
    val height = if (baselines.isEmpty()) 0.0 else median(DoubleArray(baselines.size) { baselines[it].height }) / zoom
    return PhotoLines(rows, height)
}

/** Page-space bounding box of an image-space polygon outline given as interleaved x, y. */
fun pageBox(
    pose: PageModel.Pose,
    outline: DoubleArray,
): DoubleArray {
    val box = doubleArrayOf(Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE)
    val page = DoubleArray(3)
    for (i in 0 until outline.size / 2) {
        pose.inverse(outline[2 * i], outline[2 * i + 1], page)
        box[0] = minOf(box[0], page[0])
        box[1] = minOf(box[1], page[1])
        box[2] = maxOf(box[2], page[0])
        box[3] = maxOf(box[3], page[1])
    }
    return box
}

/** Points along the edges of [rect], clockwise from the top left. */
fun outlineOf(rect: Rect): DoubleArray {
    val steps = 32
    val out = DoubleArray(steps * 4 * 2)
    for (i in 0 until steps) {
        val t = i / steps.toDouble()
        val x = rect.x + t * rect.width
        val y = rect.y + t * rect.height
        val points =
            doubleArrayOf(
                x,
                rect.y.toDouble(),
                (rect.x + rect.width).toDouble(),
                y,
                rect.x + rect.width - t * rect.width,
                (rect.y + rect.height).toDouble(),
                rect.x.toDouble(),
                rect.y + rect.height - t * rect.height,
            )
        for (side in 0 until 4) {
            out[(side * steps + i) * 2] = points[side * 2]
            out[(side * steps + i) * 2 + 1] = points[side * 2 + 1]
        }
    }
    return out
}

/** Refits on the text of the flattened page, which finds more and straighter lines; null when it is lost. */
private fun refine(
    gray: Mat,
    region: Rect,
    model: PageModel,
    scale: Double,
    start: Pair<Fit, List<Row>>,
): Refined? {
    var (fit, rows) = start
    var height = 0.0
    var passes = 0
    while (passes++ < PASSES) {
        val pose = model.Pose(fit.params)
        val text = flatText(gray, pose, scale, region)?.takeIf { it.lines.isNotEmpty() } ?: return null
        height = medianHeight(text.glyphs, text.lines)
        val merged = mergeLines(text.glyphs, text.lines, height).mapNotNull { baseline(text.glyphs, it) }
        if (merged.size < MIN_ROWS) break
        rows = rowsOf(merged, back(pose, text.window))
        fit = PageFitter(model, rows).fit(fit.params, verticalsOf(text, pose))
    }
    return Refined(fit, rows, height)
}

private class Refined(
    val fit: Fit,
    val rows: List<Row>,
    val height: Double,
)

private fun trusted(
    gray: Mat,
    region: Rect,
    model: PageModel,
    rows: List<Row>,
    zoom: Double,
): PageSolution? {
    val fitter = PageFitter(model, rows)
    val first = fitter.fit(fitter.initial(CURL_TERMS))
    val scale = unitScale(model, first.params, rows)
    val refined = scale?.let { refine(gray, region, model, it * zoom, first to rows) } ?: return null
    val extent = textExtent(model.Pose(refined.fit.params), refined.rows)
    val solution = PageSolution(model, refined.fit.params, scale, region, extent.first, extent.second)
    val height = refined.height / zoom
    val reliable = refined.fit.medianError < 0.07 * height && refined.fit.p95Error < 0.22 * height
    return solution.takeIf { reliable && isSane(it) }
}

/** Fits the curled page to the text in [region]; null when the text cannot be trusted to drive it. */
fun solvePage(
    gray: Mat,
    region: Rect,
    focal35mm: Double,
): PageSolution? {
    val model = PageModel(gray.cols(), gray.rows(), focal35mm)
    val plain = photoRows(gray, region, 1.0)
    val zoom = minOf(SMALL_PRINT_ZOOM, sqrt(MAX_ZOOMED_PIXELS / region.area()))
    // letters of a page photographed from afar are too small for the text finder until magnified, and a few lines need them all
    val unclear = plain.height < SMALL_PRINT || plain.rows.size in 2 until MIN_ROWS
    return solveFrom(gray, region, model, plain.rows, 1.0)
        ?: if (unclear && zoom > 1.2) solveFrom(gray, region, model, photoRows(gray, region, zoom).rows, zoom) else null
}

private fun solveFrom(
    gray: Mat,
    region: Rect,
    model: PageModel,
    rows: List<Row>,
    zoom: Double,
): PageSolution? {
    val enough = rows.size >= MIN_ROWS && rows.sumOf { it.size } >= MIN_POINTS
    return if (enough) trusted(gray, region, model, rows, zoom) else null
}

/** Flat x range covered by the fitted text rows. */
private fun textExtent(
    pose: PageModel.Pose,
    rows: List<Row>,
): Pair<Double, Double> {
    val page = DoubleArray(3)
    val xs =
        rows.flatMap { row ->
            (0 until row.size).map {
                pose.inverse(row.points[2 * it], row.points[2 * it + 1], page)
                pose.flatX(page[0])
            }
        }
    return xs.min() to xs.max()
}

private fun unitScale(
    model: PageModel,
    params: DoubleArray,
    rows: List<Row>,
): Double? {
    val pose = model.Pose(params)
    val page = DoubleArray(3)
    val depths =
        rows.flatMap { row ->
            (0 until row.size).map {
                pose.inverse(row.points[2 * it], row.points[2 * it + 1], page)
                page[2]
            }
        }
    val scale = model.focal / median(depths.toDoubleArray())
    return scale.takeIf { it.isFinite() && it > 0 }
}
