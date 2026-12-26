// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.pipeline

import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.imaging.PhotoInput
import com.yanlisdefteri.imaging.ProcessWarning
import com.yanlisdefteri.imaging.ProcessedImage
import com.yanlisdefteri.imaging.enhance.Enhanced
import com.yanlisdefteri.imaging.enhance.colorize
import com.yanlisdefteri.imaging.enhance.enhance
import com.yanlisdefteri.imaging.enhance.hasTint
import com.yanlisdefteri.imaging.ops.Mats
import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.percentile
import com.yanlisdefteri.imaging.ops.releaseOnFailure
import com.yanlisdefteri.imaging.ops.resized
import com.yanlisdefteri.imaging.ops.rotateQuarter
import com.yanlisdefteri.imaging.ops.toGray
import com.yanlisdefteri.imaging.ops.withMats
import com.yanlisdefteri.imaging.page.outlineOf
import com.yanlisdefteri.imaging.text.textScale
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc
import java.util.EnumSet
import kotlin.math.abs

private const val DEFAULT_FOCAL = 26.0
private const val DIGITAL_WHITE_SHARE = 0.5
private const val GLYPH_TO_10PT = 0.58
private const val LOW_DPI = 200

/** Source dpi assuming the median glyph belongs to 10 point print. */
fun dpiOf(glyphHeight: Double): Int = Math.round(glyphHeight / GLYPH_TO_10PT * 72 / 10).toInt()

/** Rendered pages (PDF) are already flat and white; cleaning would only damage them. */
private fun isDigital(view: Mat): Boolean {
    val gray = toGray(view)
    val white = Mat()
    Core.inRange(gray, Scalar(254.0), Scalar(255.0), white)
    val share = Core.countNonZero(white).toDouble() / gray.total()
    gray.release()
    white.release()
    return share > DIGITAL_WHITE_SHARE
}

/** Three channel upright view; shares the photo's pixels when nothing has to change. */
private fun uprightColor(
    bgr: Mat,
    turns: Int,
): Mat {
    if (bgr.channels() == 3) {
        return if (Math.floorMod(turns, 4) == 0) bgr.submat(0, bgr.rows(), 0, bgr.cols()) else rotateQuarter(bgr, turns)
    }
    val color = Mat()
    Imgproc.cvtColor(bgr, color, if (bgr.channels() == 1) Imgproc.COLOR_GRAY2BGR else Imgproc.COLOR_BGRA2BGR)
    val out = rotateQuarter(color, turns)
    color.release()
    return out
}

private class Source(
    val bgr: Mat,
    val crop: Rect,
    val corners: List<Point>?,
    // the part of the recipe crop inside the corners, when both were given
    val asked: List<Point>?,
    val hinted: Boolean,
    // working pixels per photo pixel
    val scale: Double,
)

private class Rendered(
    val flat: Flat,
    // working pixels per photo pixel
    val scale: Double,
    val digital: Boolean,
)

internal fun cornersOf(rect: Rect): List<Point> =
    listOf(
        Point(rect.x.toDouble(), rect.y.toDouble()),
        Point((rect.x + rect.width).toDouble(), rect.y.toDouble()),
        Point((rect.x + rect.width).toDouble(), (rect.y + rect.height).toDouble()),
        Point(rect.x.toDouble(), (rect.y + rect.height).toDouble()),
    )

class Processor(
    private val cache: ModelCache = ModelCache(),
) {
    fun process(
        photo: PhotoInput,
        recipe: EditRecipe,
    ): ProcessedImage {
        require(!photo.bgr.empty()) { "Görüntü boş" }
        return withMats { m ->
            val warnings = EnumSet.noneOf(ProcessWarning::class.java)
            val source = sourceOf(photo.bgr, recipe, warnings, m)
            val view = m.track(source.bgr.submat(source.crop))
            if (source.corners == null && isDigital(view)) {
                digital(source, view, recipe, warnings, m)
            } else {
                clean(working(source, view, m), recipe, photo.focal35mm ?: DEFAULT_FOCAL, warnings, m)
            }
        }
    }

    private fun sourceOf(
        bgr: Mat,
        recipe: EditRecipe,
        warnings: EnumSet<ProcessWarning>,
        m: Mats,
    ): Source {
        val upright = m.track(uprightColor(bgr, recipe.quarterTurns))
        val corners = recipe.corners?.let { orderedCorners(it, upright.cols(), upright.rows()) }
        if (recipe.corners != null && corners == null) warnings.add(ProcessWarning.CORNERS_REJECTED)
        val given = recipe.crop?.let { pixelRect(it, upright.cols(), upright.rows()) }
        val bounds = corners?.let { boundsOf(it, upright.cols(), upright.rows()) }
        val crop = bounds ?: given ?: Rect(0, 0, upright.cols(), upright.rows())
        // a hand made crop is final; otherwise the given box only says which question is wanted
        val hinted = !recipe.cropExact && (recipe.crop != null || corners != null)
        val asked = if (corners != null && given != null) within(corners, given) else null
        return Source(upright, crop, corners, asked, hinted, 1.0)
    }

    /** Very large print is shrunk first, since the text finder works with a limited letter size. */
    private fun working(
        source: Source,
        view: Mat,
        m: Mats,
    ): Source {
        val scale = textScale(view)
        if (scale >= 1.0) return source
        val small = m.track(resized(source.bgr, scale))

        fun shrunk(rect: Rect): Rect {
            val x = (rect.x * scale).toInt().coerceAtMost(small.cols() - 1)
            val y = (rect.y * scale).toInt().coerceAtMost(small.rows() - 1)
            val width = (rect.width * scale).toInt().coerceIn(1, small.cols() - x)
            return Rect(x, y, width, (rect.height * scale).toInt().coerceIn(1, small.rows() - y))
        }

        fun moved(points: List<Point>) = points.map { Point(it.x * scale, it.y * scale) }
        return Source(small, shrunk(source.crop), source.corners?.let(::moved), source.asked?.let(::moved), source.hinted, scale)
    }

    private fun digital(
        source: Source,
        view: Mat,
        recipe: EditRecipe,
        warnings: EnumSet<ProcessWarning>,
        m: Mats,
    ): ProcessedImage {
        val crop = source.crop
        val flat =
            if (source.hinted) {
                levelBlock(source.bgr, crop, cornersOf(crop))
            } else {
                val scale = minOf(1.0, fitScale(crop.area()))
                Flat(if (scale < 1) resized(view, scale) else view.clone(), null, scale, false)
            }
        m.track(flat.image)
        val tinted = hasTint(flat.image)
        return finish(colorize(flat.image.clone(), recipe.color, tinted), recipe, Rendered(flat, source.scale, true), warnings)
    }

    private fun clean(
        source: Source,
        recipe: EditRecipe,
        focal: Double,
        warnings: EnumSet<ProcessWarning>,
        m: Mats,
    ): ProcessedImage {
        // a hand made crop inside hand set corners is taken from the corrected plane as it is
        val bend = recipe.flatten && !(recipe.cropExact && source.asked != null)
        val flat = geometry(source, bend, focal, m)
        m.track(flat.image)
        flat.outline?.let { m.track(it) }
        if (bend && !flat.flattened) warnings.add(ProcessWarning.FLATTEN_SKIPPED)
        val height = textStats(flat.image).height
        val enhanced = enhance(flat.image, recipe, height)
        enhanced.image.releaseOnFailure {
            flat.outline?.let { clearOutside(enhanced.image, it) }
            if (flat.kept.isNotEmpty()) dropEdgeScraps(enhanced.image, flat.kept)
            if (!recipe.cropExact) tidyEdges(enhanced.image, flat.image, height)
        }
        return finish(enhanced, recipe, Rendered(flat, source.scale, false), warnings)
    }

    private fun bent(
        source: Source,
        focal: Double,
        m: Mats,
    ): Flat? {
        val usable = focal.takeIf { it in 10.0..200.0 } ?: DEFAULT_FOCAL
        val gray = m.track(toGray(source.bgr))
        return cache.solve(gray, source.crop, usable)?.let { solution ->
            val shape = source.asked ?: source.corners
            val hint = source.asked?.let { boundsOf(it, source.bgr.cols(), source.bgr.rows()) } ?: source.crop
            val view = m.track(source.bgr.submat(hint))
            val height = textStats(view).height
            val around = shape?.let { outlineOfPolygon(it) } ?: outlineOf(hint)
            if (source.hinted) {
                bentBlock(source.bgr, hint, around, solution, height)
            } else {
                flattenCrop(source.bgr, hint, around, solution, height)
            }
        }
    }

    /** Page model first; otherwise the plain geometry of the four corners or the deskewed crop. */
    private fun geometry(
        source: Source,
        bend: Boolean,
        focal: Double,
        m: Mats,
    ): Flat =
        (if (bend) bent(source, focal, m) else null)
            ?: if (source.hinted) plain(source) else exact(source)

    private fun plain(source: Source): Flat =
        source.corners?.let { cornerBlock(source.bgr, it, source.asked) }
            ?: levelBlock(source.bgr, source.crop, cornersOf(source.crop))

    private fun exact(source: Source): Flat =
        source.corners?.let { cornerCrop(source.bgr, it, source.asked) }
            ?: deskewCrop(source.bgr, source.crop)

    private fun finish(
        enhanced: Enhanced,
        recipe: EditRecipe,
        rendered: Rendered,
        warnings: EnumSet<ProcessWarning>,
    ): ProcessedImage {
        var image = enhanced.image
        var stats = image.releaseOnFailure { textStats(image) }
        if (!recipe.cropExact) image = trimToInk(image, stats.height, rendered.digital)
        return image.releaseOnFailure {
            val extra = recipe.fineRotation.takeIf { it.isFinite() } ?: 0.0
            val turning = abs(extra) > 0.01
            if (turning) {
                val turned = rotated(image, -extra)
                image.release()
                image = turned
            }
            // padding and turning can push a crop that fitted over the output limit again
            val shrink = minOf(1.0, fitScale(image.total().toDouble()))
            if (shrink < 1) {
                val small = resized(image, shrink)
                image.release()
                image = small
            }
            // trimming white borders alone does not change what the lines measure
            if (turning || shrink < 1) stats = textStats(image)
            val gray = toGray(image)
            val level = percentile(gray.bytes(), 0.5)
            gray.release()
            val dpi = dpiOf(stats.height / (rendered.flat.sourceScale * rendered.scale * shrink))
            if (dpi < LOW_DPI) warnings.add(ProcessWarning.LOW_RESOLUTION)
            val tilt = tiltOf(stats)
            ProcessedImage(image, stats.height, dpi, enhanced.hasColor, rendered.flat.flattened, tilt, level, warnings)
        }
    }
}
