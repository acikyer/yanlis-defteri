package com.yanlisdefteri.imaging

import com.yanlisdefteri.core.edit.ColorMode
import com.yanlisdefteri.core.edit.EditRecipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ProcessTest {
    private val engine = Engines.engine

    private fun process(
        page: org.opencv.core.Mat,
        shot: Shot = Shot(),
        recipe: EditRecipe = EditRecipe(),
    ): ProcessedImage = engine.process(PhotoInput(shoot(page, shot), 26.0), recipe)

    @Test
    fun curledTiltedPageComesOutStraight() {
        val result = process(textPage())
        val errors = lineErrors(result.image)
        assertTrue(result.flattened)
        assertTrue("lines=${errors.size}", errors.size >= 10)
        val tilt = errors.map { it.first }.sorted()[errors.size * 95 / 100]
        val bend = errors.map { it.second }.sorted()[errors.size * 95 / 100]
        assertTrue("tilt=$tilt", tilt <= 0.5)
        assertTrue("bend=$bend", bend <= 0.5)
        assertTrue("reported=${result.residualTiltDeg}", result.residualTiltDeg <= 0.5)
    }

    @Test
    fun paperBecomesWhiteAndEven() {
        val result = process(textPage(), Shot(shade = 0.5))
        val image = result.image
        assertTrue("level=${paperLevel(image)}", paperLevel(image) >= 245)
        val levels =
            (0 until 16).map {
                val tile =
                    image.submat(
                        it / 4 * image.rows() / 4,
                        (it / 4 + 1) * image.rows() / 4,
                        it % 4 * image.cols() / 4,
                        (it % 4 + 1) * image.cols() / 4,
                    )
                paperLevel(tile)
            }
        assertTrue("levels=$levels", levels.max() - levels.min() <= 0.05 * 255)
        assertEquals(result.backgroundLevel, 255)
    }

    @Test
    fun noLetterOrMarkIsLost() {
        val page = textPage()
        val expected = inkCount(page)
        val result = process(page)
        val found = inkCount(result.image)
        assertTrue("expected=$expected found=$found", found >= expected * 0.98 && found <= expected * 1.04)
    }

    @Test
    fun textOnlyPageBecomesGrayAndPicturesKeepColour() {
        val text = process(textPage())
        val figure = process(figurePage())
        assertFalse(text.hasColor)
        assertEquals(1, text.image.channels())
        assertTrue(figure.hasColor)
        assertTrue("red=${redPixels(figure.image)}", redPixels(figure.image) > 15_000)
        val forced = process(figurePage(), recipe = EditRecipe(color = ColorMode.GRAY))
        assertEquals(1, forced.image.channels())
    }

    @Test
    fun sharpCleanScanIsLeftAsItIs() {
        val page = textPage()
        val result = engine.process(PhotoInput(page, null), EditRecipe())
        assertFalse(result.flattened)
        assertTrue(result.warnings.isEmpty())
        assertEquals(inkCount(page), inkCount(result.image))
        assertTrue(abs(result.image.cols() - 1300) < 200)
    }

    @Test
    fun flattenOffOnlyDeskews() {
        val result = process(textPage(), Shot(curl = 0.0, pitch = 0.0, angle = 5.0), EditRecipe(flatten = false))
        assertFalse(result.flattened)
        assertTrue(result.warnings.none { it == ProcessWarning.FLATTEN_SKIPPED })
        assertTrue("tilt=${result.residualTiltDeg}", result.residualTiltDeg <= 0.5)
        // rotating must not leave dark wedges around the turned crop
        val expected = inkCount(textPage())
        assertTrue("ink=${inkCount(result.image)} of $expected", inkCount(result.image) <= expected * 1.05)
    }

    @Test
    fun fineRotationTurnsTheResultClockwise() {
        val result = process(textPage(), recipe = EditRecipe(fineRotation = 4.0))
        assertEquals(4.0, result.residualTiltDeg, 0.6)
    }

    @Test
    fun cropKeepsOnlyTheAskedPart() {
        val crop =
            com.yanlisdefteri.core.edit
                .NormRect(0.0, 0.0, 1.0, 0.45)
        val whole = process(textPage())
        val half = process(textPage(), recipe = EditRecipe(crop = crop))
        assertTrue("${half.image.rows()} vs ${whole.image.rows()}", half.image.rows() < 0.65 * whole.image.rows())
        assertTrue(lineErrors(half.image).size in 4..9)
    }

    @Test
    fun secondQuestionOfTheSamePhotoReusesTheModel() {
        val photo = PhotoInput(shoot(textPage()), 26.0)
        val first = engine.process(photo, EditRecipe())
        val crop =
            com.yanlisdefteri.core.edit
                .NormRect(0.05, 0.1, 0.95, 0.5)
        val second = engine.process(photo, EditRecipe(crop = crop))
        assertTrue(first.flattened && second.flattened)
        assertTrue(second.residualTiltDeg <= 0.5)
    }

    @Test
    fun resolutionIsReported() {
        val result = process(textPage())
        assertTrue("h=${result.textHeightPx}", result.textHeightPx in 18.0..45.0)
        assertTrue("dpi=${result.sourceDpi}", result.sourceDpi in 180..420)
    }
}
