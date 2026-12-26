package com.yanlisdefteri.app.ui.scan

import android.util.Size
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private const val TARGET_WIDTH = 2560
private const val TARGET_HEIGHT = 1920
private val TARGET = Size(TARGET_WIDTH, TARGET_HEIGHT)
private const val SMALLEST_PIXELS = 1920 * 1440
private const val WANTED_ZOOM = 1.5f
private const val FOUR_THIRDS = 4f / 3f
private const val RATIO_SLACK = 0.02f

/** 14 mm'lik kod 15 cm'den modül başına birkaç piksel kalsın diye büyük kare istenir. */
internal fun analysisResolution(): ResolutionSelector =
    ResolutionSelector
        .Builder()
        .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
        .setResolutionStrategy(ResolutionStrategy(TARGET, ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
        .setResolutionFilter { sizes, _ -> preferredAnalysisSizes(sizes) }
        .build()

/** Önce hedefe en yakın yeterli boy, sonra daha büyükler, en son küçükler. */
internal fun preferredAnalysisSizes(sizes: List<Size>): List<Size> {
    val target = TARGET.width * TARGET.height

    fun pixels(size: Size) = size.width * size.height

    fun group(size: Size) =
        when {
            pixels(size) in SMALLEST_PIXELS..target -> 0
            pixels(size) > target -> 1
            else -> 2
        }

    fun otherShape(size: Size) =
        abs(max(size.width, size.height).toFloat() / min(size.width, size.height) - FOUR_THIRDS) > RATIO_SLACK

    return sizes.sortedWith(compareBy({ group(it) }, { group(it) < 2 && otherShape(it) }, { abs(pixels(it) - target) }))
}

/** Telefon 15 cm'de tutulunca kod yeterince büyük görünsün. */
internal fun defaultZoom(maximum: Float): Float = min(WANTED_ZOOM, max(1f, maximum))
