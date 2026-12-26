package com.yanlisdefteri.app.ui.topics

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.yanlisdefteri.app.ui.theme.AppColors
import com.yanlisdefteri.app.ui.theme.DarkAppColors
import com.yanlisdefteri.app.ui.theme.LightAppColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val AA_NORMAL_TEXT = 4.5f
private const val AA_NON_TEXT = 3f

class TopicColorsTest {
    @Test
    fun lightTileTextMeetsAa() = assertEquals(emptyList<TopicLevel>(), weakTiles(LightAppColors))

    @Test
    fun darkTileTextMeetsAa() = assertEquals(emptyList<TopicLevel>(), weakTiles(DarkAppColors))

    @Test
    fun tileTonesAreDistinct() {
        listOf(LightAppColors, DarkAppColors).forEach { colors ->
            val containers = TopicLevel.entries.map { colors.tileTone(it).container }
            assertEquals(TopicLevel.entries.size, containers.toSet().size)
        }
    }

    @Test
    fun bookCoversStandOutFromTheBackgroundInBothThemes() {
        listOf(LightAppColors, DarkAppColors).forEach { colors ->
            colors.bookCovers().forEach { assertTrue("$it", ratio(it, colors.background) >= AA_NON_TEXT) }
        }
    }

    @Test
    fun bookCoverIsStablePerName() {
        val colors = LightAppColors

        assertEquals(colors.bookCover("Fen soru bankası"), colors.bookCover("Fen soru bankası"))
        assertEquals(3, listOf("a", "b", "c").map { colors.bookCover(it) }.toSet().size)
    }

    private fun weakTiles(colors: AppColors): List<TopicLevel> =
        TopicLevel.entries.filter {
            val tone = colors.tileTone(it)
            ratio(tone.content, tone.container) < AA_NORMAL_TEXT
        }

    private fun ratio(
        first: Color,
        second: Color,
    ): Float {
        val lighter = maxOf(first.luminance(), second.luminance())
        val darker = minOf(first.luminance(), second.luminance())
        return (lighter + 0.05f) / (darker + 0.05f)
    }
}
