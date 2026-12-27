// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.enhance

import com.yanlisdefteri.core.edit.ColorMode
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.releaseOnFailure
import com.yanlisdefteri.imaging.ops.toGray
import com.yanlisdefteri.imaging.ops.withMats
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.Scalar

private const val REFERENCE_HEIGHT = 40.0
private const val COLOR_SHARE = 0.0006

class Enhanced(
    val image: Mat,
    val hasColor: Boolean,
)

fun hasColor(bgr: Mat): Boolean = colorShare(bgr, 60) > COLOR_SHARE

/** Any colour at all, however pale; for rendered pages, where there is no noise. */
fun hasTint(bgr: Mat): Boolean = colorShare(bgr, 12) > COLOR_SHARE

private fun colorShare(
    bgr: Mat,
    spread: Int,
): Double {
    if (bgr.channels() < 3) return 0.0
    val pixels = bgr.bytes()
    var colored = 0
    for (i in 0 until pixels.size / 3) {
        val b = pixels[3 * i].toInt() and 0xff
        val g = pixels[3 * i + 1].toInt() and 0xff
        val r = pixels[3 * i + 2].toInt() and 0xff
        if (maxOf(b, g, r) - minOf(b, g, r) > spread) colored++
    }
    return colored * 3.0 / pixels.size
}

/** Applies the colour mode; takes ownership of [image]. [marked] keeps a coloured answer mark in colour. */
fun colorize(
    image: Mat,
    mode: ColorMode,
    marked: Boolean = false,
): Enhanced =
    image.releaseOnFailure {
        val colored = mode != ColorMode.GRAY && (marked || hasColor(image))
        if (mode == ColorMode.COLOR || colored || image.channels() == 1) {
            Enhanced(image, colored)
        } else {
            val gray = toGray(image)
            image.release()
            Enhanced(gray, false)
        }
    }

/** Cleans a flattened photo crop: even paper, crisp ink, optional pen removal. Caller owns the result. */
fun enhance(
    photo: Mat,
    recipe: EditRecipe,
    textHeight: Double,
): Enhanced =
    withMats { m ->
        val bgr = m.track(balanced(photo))
        val scale = (textHeight / REFERENCE_HEIGHT).coerceIn(0.3, 2.5)
        val settings = ToneSettings(recipe.shadow, recipe.contrast, recipe.sharpness)
        val factor = (0.12 / scale).coerceIn(0.06, 0.3)
        val steps = SharpSteps(bgr)
        val hulls = m.track(figureHulls(bgr, scale, shadowAware = true, steps))
        // pale fills must neither count as paper nor be bleached with it
        val pale = m.track(paleMask(bgr, textHeight, steps))
        Core.bitwise_or(hulls, pale, hulls)
        val fills = fillMask(bgr, textHeight, steps)
        m.track(fills.owner)
        m.track(fills.core)
        val filled = m.track(fills.mask())
        Core.bitwise_or(hulls, filled, hulls)
        // neither is a printed picture at the border, which its own light parts would bleach
        val pictures = m.track(borderPictures(bgr, factor, steps))
        Core.bitwise_or(hulls, pictures, hulls)
        val background = m.track(paperBackground(bgr, hulls, factor, steps))
        val normalized = m.track(normalize(bgr, background, settings))
        val pen = scanPen(normalized, textHeight)
        val wipe = pen.wipe?.let { m.track(it) }
        if (recipe.erasePen && wipe != null) {
            normalized.setTo(Scalar(NORM.toDouble(), NORM.toDouble(), NORM.toDouble()), wipe)
        }
        val figures = m.track(figureMask(normalized, hulls, scale))
        Core.bitwise_or(figures, pale, figures)
        // text levels would push a gray fill to black and swap which of two is darker
        Core.bitwise_or(figures, filled, figures)
        Core.bitwise_or(figures, pictures, figures)
        val toned = applyTone(normalized, figures, settings, scale)
        toned.releaseOnFailure {
            despeckle(toned, figures, textHeight, normalized)
            keepFaint(toned, normalized, m.track(strokeMask(normalized, textHeight)), fills)
        }
        colorize(toned, recipe.color, pen.keptMark || Core.countNonZero(pale) > 0)
    }
