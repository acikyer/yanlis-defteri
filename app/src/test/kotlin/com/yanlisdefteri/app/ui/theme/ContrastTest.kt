package com.yanlisdefteri.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.yanlisdefteri.app.ui.components.ButtonKind
import com.yanlisdefteri.app.ui.components.buttonColors
import org.junit.Assert.assertEquals
import org.junit.Test

private const val AA_NORMAL_TEXT = 4.5f
private const val AA_NON_TEXT = 3f
private const val GRID_ALPHA = 0.13f

class ContrastTest {
    @Test
    fun lightThemeTextPairsMeetAa() = assertEquals(emptyList<String>(), failures(LightAppColors))

    @Test
    fun darkThemeTextPairsMeetAa() = assertEquals(emptyList<String>(), failures(DarkAppColors))

    @Test
    fun lightThemeControlBordersMeetNonTextContrast() = assertEquals(emptyList<String>(), borderFailures(LightAppColors))

    @Test
    fun darkThemeControlBordersMeetNonTextContrast() = assertEquals(emptyList<String>(), borderFailures(DarkAppColors))

    @Test
    fun ratioMatchesWcagReferenceValues() {
        assertEquals(21f, ratio(Color.Black, Color.White), 0.01f)
        assertEquals(1f, ratio(Color.White, Color.White), 0.01f)
    }

    private fun borderFailures(c: AppColors): List<String> =
        listOf("checkBorder" to c.checkBorder, "fieldBorder" to c.fieldBorder).flatMap { (name, border) ->
            listOf("background" to c.background, "surface" to c.surface)
                .filter { (_, ground) -> ratio(border, ground) < AA_NON_TEXT }
                .map { (groundName, ground) -> "$name/$groundName ${ratio(border, ground)}" }
        }

    private fun failures(c: AppColors): List<String> =
        pairs(c)
            .filter { (_, pair) -> ratio(pair.first, pair.second) < AA_NORMAL_TEXT }
            .map { (name, pair) -> "$name ${ratio(pair.first, pair.second)}" }

    private fun pairs(c: AppColors): List<Pair<String, Pair<Color, Color>>> {
        val grounds = mapOf("background" to c.background, "surface" to c.surface)
        val tintedGrounds = grounds + ("tint" to c.tint)
        val onTinted = mapOf("ink" to c.ink, "muted" to c.muted, "accent" to c.accent)
        val onPlain = mapOf("danger" to c.danger, "success" to c.success)
        val combined =
            onTinted.flatMap { (text, color) -> tintedGrounds.map { "$text/${it.key}" to (color to it.value) } } +
                onPlain.flatMap { (text, color) -> grounds.map { "$text/${it.key}" to (color to it.value) } }
        val buttons =
            ButtonKind.entries.map { kind ->
                val (container, content) = c.buttonColors(kind)
                "button $kind" to (content to container)
            }
        val gridLine = Color.White.copy(alpha = GRID_ALPHA).compositeOver(c.hero)
        val named =
            listOf(
                "onBrand/brand" to (c.onBrand to c.brand),
                "onTint/tint" to (c.onTint to c.tint),
                "onHero/hero" to (c.onHero to c.hero),
                "onHero/gridLine" to (c.onHero to gridLine),
                "onHighlight/highlight" to (c.onHighlight to c.highlight),
                "ink/warningSurface" to (c.ink to c.warningSurface),
                "onInverse/inverse" to (c.onInverse to c.inverse),
            )
        return combined + buttons + named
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
