// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.pipeline

import com.yanlisdefteri.imaging.block.Found
import com.yanlisdefteri.imaging.block.questionBlock
import com.yanlisdefteri.imaging.ops.median
import com.yanlisdefteri.imaging.ops.releaseOnFailure
import com.yanlisdefteri.imaging.ops.resized
import com.yanlisdefteri.imaging.ops.withMats
import com.yanlisdefteri.imaging.page.PageSolution
import com.yanlisdefteri.imaging.page.PageWindow
import com.yanlisdefteri.imaging.page.outlineOf
import com.yanlisdefteri.imaging.page.pageBox
import com.yanlisdefteri.imaging.page.renderPage
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.imgproc.Imgproc
import kotlin.math.abs
import kotlin.math.sqrt

/** Text height, in pixels, that is enough for finding the question block. */
private const val ANALYSIS_HEIGHT = 18.0
private const val AROUND = 0.25
private const val ABOVE = 0.12
private const val SLOP = 0.08

// finding the question needs finer detail than the output limit leaves on a wide window
private const val ANALYSIS_PIXELS = 8_000_000.0

/** The window around a hint in which the question is searched for. */
fun searchWindow(
    hint: Rect,
    bgr: Mat,
): Rect {
    // a rough box can be off by a share of the photo, which is large next to a short question
    val across = maxOf(AROUND, SLOP * bgr.cols() / hint.width)
    val along = maxOf(ABOVE, SLOP * bgr.rows() / hint.height)
    return grown(hint, across, along, bgr.cols(), bgr.rows())
}

private fun boundsIn(
    points: List<Point>,
    width: Int,
    height: Int,
): Rect = boundsOf(points, width, height)

/** Finds the question on the bent page and renders just that part flat; null when implausible. */
fun bentBlock(
    bgr: Mat,
    hint: Rect,
    outline: DoubleArray,
    solution: PageSolution,
    sourceHeight: Double,
): Flat? =
    withMats { m ->
        val pose = solution.pose()
        val box = pageBox(pose, outlineOf(searchWindow(hint, bgr)))
        val wanted = (ANALYSIS_HEIGHT / sourceHeight).coerceIn(0.5, 1.0)
        val area = (box[2] - box[0]) * (box[3] - box[1]) * solution.unitScale * solution.unitScale
        val scale = solution.unitScale * minOf(wanted, sqrt(ANALYSIS_PIXELS / maxOf(area, 1.0)))
        val width = (box[2] - box[0]) * scale
        val height = (box[3] - box[1]) * scale
        val longest = 2.0 * (bgr.cols() + bgr.rows())
        if (width !in 8.0..longest || height !in 8.0..longest) return@withMats null
        val window = PageWindow(box[0], box[1], width.toInt(), height.toInt(), scale)
        val flat = m.track(renderPage(bgr, pose, window, Imgproc.INTER_LINEAR, Core.BORDER_CONSTANT))
        val page = DoubleArray(3)
        val polygon =
            List(outline.size / 2) {
                pose.inverse(outline[2 * it], outline[2 * it + 1], page)
                Point((page[0] - box[0]) * scale, (page[1] - box[1]) * scale)
            }
        val whole = { Found(boundsIn(polygon, window.width, window.height), emptyList(), emptyList()) }
        val found = questionBlock(flat, polygon) ?: whole()
        rendered(bgr, solution, window, found, sourceHeight)
    }

private fun rendered(
    bgr: Mat,
    solution: PageSolution,
    window: PageWindow,
    block: Found,
    sourceHeight: Double,
): Flat? {
    val found = block.box
    val rawWidth = found.width / window.scale * solution.unitScale
    val rawHeight = found.height / window.scale * solution.unitScale
    if (rawWidth < 8 || rawHeight < 8) return null
    val upscale = upscaleFor(sourceHeight, rawWidth * rawHeight)
    val target =
        PageWindow(
            window.u(found.x.toDouble()),
            window.v(found.y.toDouble()),
            (rawWidth * upscale).toInt(),
            (rawHeight * upscale).toInt(),
            solution.unitScale * upscale,
        )
    return finished(renderPage(bgr, solution.pose(), target), block, target.scale / window.scale, upscale, true)
}

private fun finished(
    image: Mat,
    block: Found,
    scale: Double,
    upscale: Double,
    flattened: Boolean,
): Flat =
    image.releaseOnFailure {
        eraseRules(image, block.rules.map { placed(it, block.box, scale, image) })
        Flat(image, null, upscale, flattened, block.kept.map { placed(it, block.box, scale, image) })
    }

internal fun cut(
    plane: Mat,
    block: Found,
    sourceHeight: Double,
    planeScale: Double = 1.0,
): Flat {
    val found = block.box
    val view = plane.submat(found)
    val upscale = upscaleFor(sourceHeight, found.area())
    val out = resized(view, upscale)
    view.release()
    return finished(out, block, upscale, upscale * planeScale, false)
}

internal fun blockOrHint(
    plane: Mat,
    polygon: List<Point>,
): Found = questionBlock(plane, polygon) ?: Found(boundsIn(polygon, plane.cols(), plane.rows()), emptyList(), emptyList())

/** Without a page model: level the text of the window, then cut the question out of it. */
fun levelBlock(
    bgr: Mat,
    hint: Rect,
    hintCorners: List<Point>,
): Flat =
    withMats { m ->
        val window = searchWindow(hint, bgr)
        val stats = textStats(m.track(bgr.submat(hint)))
        val angle = if (stats.slopes.size >= 2) median(stats.slopes) else 0.0
        val turn = if (abs(angle) in 0.15..30.0) angle else 0.0
        val view = m.track(bgr.submat(window))
        val level = if (turn == 0.0) view else m.track(rotated(view, turn, Core.BORDER_REPLICATE))
        val local = hintCorners.map { Point(it.x - window.x, it.y - window.y) }
        val polygon = if (turn == 0.0) local else rotatedPoints(view.cols(), view.rows(), turn, local)
        cut(level, blockOrHint(level, polygon), stats.height)
    }
