package com.yanlisdefteri.app.ui.topics

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.yanlisdefteri.app.ui.theme.AppColors

private const val PALE_ALPHA = 0.16f

// Koyu zeminde aynı oran neredeyse görünmez.
private const val DARK_PALE_ALPHA = 0.28f

// Sarı açık renk olduğu için aynı belirginliğe daha yüksek oranda ulaşır.
private const val PALE_YELLOW_ALPHA = 0.32f
private const val DARK_LUMINANCE = 0.5f
private const val PLUM_ARGB = 0xFF8A2F6B
private const val LIGHT_PLUM_ARGB = 0xFFE08AC0

internal data class TileTone(
    val container: Color,
    val content: Color,
)

private fun AppColors.isDark(): Boolean = background.luminance() < DARK_LUMINANCE

internal fun AppColors.tileTone(level: TopicLevel): TileTone {
    val alpha = if (isDark()) DARK_PALE_ALPHA else PALE_ALPHA
    return when (level) {
        TopicLevel.WEAKEST -> TileTone(dangerFill, onDangerFill)
        TopicLevel.HIGH -> TileTone(danger.pale(alpha, background), ink)
        TopicLevel.MEDIUM -> TileTone(highlight.pale(PALE_YELLOW_ALPHA, background), ink)
        TopicLevel.DONE -> TileTone(success.pale(alpha, background), ink)
        TopicLevel.NONE -> TileTone(tint, muted)
    }
}

internal fun AppColors.bookCovers(): List<Color> =
    listOf(accent, success, if (isDark()) Color(LIGHT_PLUM_ARGB) else Color(PLUM_ARGB))

/** Aynı ad her açılışta aynı rengi alır. */
internal fun AppColors.bookCover(name: String): Color = bookCovers().let { it[name.hashCode().mod(it.size)] }

private fun Color.pale(
    alpha: Float,
    ground: Color,
): Color = copy(alpha = alpha).compositeOver(ground)
