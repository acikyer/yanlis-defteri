package com.yanlisdefteri.app.ui.edit

import com.yanlisdefteri.core.edit.EditRecipe
import kotlin.math.roundToInt

private const val PRINT_READY_DPI = 300
private const val SOFT_PRINT_DPI = 200
private const val MEDIUM_STRENGTH = 40
private const val STRONG_STRENGTH = 75
private const val QUARTERS = 4

enum class PrintQuality { READY, SOFT, POOR }

fun printQuality(dpi: Int): PrintQuality =
    when {
        dpi >= PRINT_READY_DPI -> PrintQuality.READY
        dpi >= SOFT_PRINT_DPI -> PrintQuality.SOFT
        else -> PrintQuality.POOR
    }

enum class Strength { OFF, LIGHT, MEDIUM, STRONG }

fun strengthOf(value: Int): Strength =
    when {
        value <= 0 -> Strength.OFF
        value < MEDIUM_STRENGTH -> Strength.LIGHT
        value < STRONG_STRENGTH -> Strength.MEDIUM
        else -> Strength.STRONG
    }

/** Orijinaldeyken yapılan her değişiklik standart ayarlardan başlar. */
private fun EditSettings.editable(): EditSettings = if (useOriginal) settingsOf(EditRecipe(quarterTurns = quarterTurns)) else this

fun EditSettings.rotated(): EditSettings = editable().let { it.copy(quarterTurns = (it.quarterTurns + 1) % QUARTERS) }

fun EditSettings.withValue(
    tool: EditTool,
    value: Float,
): EditSettings {
    val base = editable()
    val strength = value.roundToInt().coerceIn(0, MAX_STRENGTH)
    return when (tool) {
        EditTool.ROTATE -> base.copy(tiltDegrees = value.coerceIn(-MAX_TILT, MAX_TILT))
        EditTool.SHADOW -> base.copy(shadow = strength)
        EditTool.SHARPNESS -> base.copy(sharpness = strength)
        EditTool.PEN -> base
    }
}

fun EditSettings.valueOf(tool: EditTool): Float =
    when (tool) {
        EditTool.ROTATE -> tiltDegrees
        EditTool.SHADOW -> shadow.toFloat()
        EditTool.SHARPNESS -> sharpness.toFloat()
        EditTool.PEN -> 0f
    }

/** Araca dokunmanın görüntüye etkisi: Döndür çevirir, Kalem izi kapalıysa silmeyi açar. */
fun EditSettings.onToolTapped(
    tool: EditTool,
    alreadySelected: Boolean,
): EditSettings =
    when {
        tool == EditTool.ROTATE -> {
            rotated()
        }

        tool == EditTool.PEN && !alreadySelected && !erasePen -> {
            editable().copy(erasePen = true)
        }

        else -> {
            this
        }
    }

/** Bir olayın ayarları neye çevirdiği; ayar değiştirmeyen olaylar aynısını döndürür. */
internal fun EditUiState.Ready.settingsAfter(event: EditEvent): EditSettings =
    when (event) {
        is EditEvent.SelectTool -> settings.onToolTapped(event.tool, tool == event.tool)
        is EditEvent.SetValue -> settings.withValue(tool, event.value)
        is EditEvent.SetErasePen -> settings.editable().copy(erasePen = event.erase)
        EditEvent.Rotate -> settings.rotated()
        EditEvent.ShowOriginal -> EditSettings(useOriginal = true, quarterTurns = settings.quarterTurns)
        EditEvent.RestoreAutomatic -> source.automaticSettings
        else -> settings
    }
