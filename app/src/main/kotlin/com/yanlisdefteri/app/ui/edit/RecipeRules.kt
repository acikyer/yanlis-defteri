package com.yanlisdefteri.app.ui.edit

import com.yanlisdefteri.core.edit.ColorMode
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.core.geometry.QuarterTurn
import kotlin.math.abs

private const val SAME_EDGE = 1e-3

/** "Orijinale dön": geometri kalır, görüntü motorunun hiçbir işlemi uygulanmaz. */
internal fun EditRecipe.asOriginal(): EditRecipe =
    copy(
        flatten = false,
        shadow = 0,
        contrast = 0,
        sharpness = 0,
        erasePen = false,
        color = ColorMode.COLOR,
        fineRotation = 0.0,
    )

internal fun EditRecipe.isOriginal(): Boolean = this == asOriginal()

internal fun settingsOf(recipe: EditRecipe): EditSettings =
    if (recipe.isOriginal()) {
        EditSettings(useOriginal = true, quarterTurns = recipe.quarterTurns)
    } else {
        EditSettings(
            quarterTurns = recipe.quarterTurns,
            tiltDegrees = recipe.fineRotation.toFloat(),
            shadow = recipe.shadow,
            sharpness = recipe.sharpness,
            erasePen = recipe.erasePen,
        )
    }

/** Kırpma ve köşeler dönmüş görüntüye göre olduğundan yönle birlikte çevrilir. */
internal fun EditRecipe.turnedTo(turns: Int): EditRecipe {
    val delta = turns - quarterTurns
    return copy(
        quarterTurns = turns,
        crop = crop?.let { QuarterTurn.box(it, delta) },
        corners = corners?.let { QuarterTurn.corners(it, delta) },
    )
}

/** Geometri [stored] kaydından, ayar ekranında olmayan ton değerleri [tones] tarifinden gelir. */
internal fun recipeFor(
    stored: EditRecipe,
    tones: EditRecipe,
    settings: EditSettings,
): EditRecipe {
    val turned = stored.turnedTo(settings.quarterTurns)
    if (settings.useOriginal) return turned.asOriginal()
    val sameTilt = settings.tiltDegrees == turned.fineRotation.toFloat()
    return turned.copy(
        flatten = tones.flatten,
        contrast = tones.contrast,
        color = tones.color,
        shadow = settings.shadow,
        sharpness = settings.sharpness,
        erasePen = settings.erasePen,
        fineRotation = if (sameTilt) turned.fineRotation else settings.tiltDegrees.toDouble(),
    )
}

/** Sorunun alanı: kırpma, yoksa köşelerin sınırı, yoksa tüm sayfa. */
internal fun EditRecipe.area(): NormRect =
    crop
        ?: corners?.takeIf { it.isNotEmpty() }?.let { points ->
            NormRect(points.minOf { it.x }, points.minOf { it.y }, points.maxOf { it.x }, points.maxOf { it.y })
        }
        ?: NormRect(0.0, 0.0, 1.0, 1.0)

internal fun NormRect.sameAs(other: NormRect): Boolean =
    abs(left - other.left) < SAME_EDGE &&
        abs(top - other.top) < SAME_EDGE &&
        abs(right - other.right) < SAME_EDGE &&
        abs(bottom - other.bottom) < SAME_EDGE

internal fun NormRect.toCropBox(): CropBox = CropBox(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())

internal fun CropBox.toNormRect(): NormRect = NormRect(left.toDouble(), top.toDouble(), right.toDouble(), bottom.toDouble())
