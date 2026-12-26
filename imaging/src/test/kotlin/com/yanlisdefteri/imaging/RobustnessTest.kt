package com.yanlisdefteri.imaging

import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.edit.NormPoint
import com.yanlisdefteri.core.edit.NormRect
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar
import java.awt.Color

class RobustnessTest {
    private val engine = Engines.engine

    private fun process(
        image: Mat,
        recipe: EditRecipe = EditRecipe(),
    ) = engine.process(PhotoInput(image, null), recipe)

    private fun solid(
        rows: Int,
        cols: Int,
        value: Double,
    ) = Mat(rows, cols, CvType.CV_8UC3, Scalar(value, value, value))

    @Test
    fun odd_inputsNeverCrash() {
        val noise = Mat(600, 800, CvType.CV_8UC3)
        Core.randu(noise, 0.0, 255.0)
        val inputs = listOf(solid(1, 1, 0.0), solid(12, 7, 128.0), solid(900, 700, 0.0), solid(900, 700, 180.0), noise)
        for (input in inputs) {
            val result = process(input)
            assertTrue(result.image.cols() > 0 && result.image.rows() > 0)
            assertFalse(result.flattened)
            engine.proposeRegions(PhotoInput(input, null), 1)
            engine.snapCrop(PhotoInput(input, null), 0, NormRect(0.2, 0.2, 0.8, 0.8))
            engine.detectQuarterTurns(PhotoInput(input, null))
            engine.measure(PhotoInput(input, null))
        }
    }

    @Test
    fun emptyImageIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { process(Mat()) }
    }

    @Test
    fun veryLargePhotoIsProcessedWithABoundedResult() {
        val large =
            com.yanlisdefteri.imaging.ops
                .resized(shoot(textPage()), 3.0)
        val result = process(large)
        assertTrue("${result.image.size()}", result.image.total() <= 9_000_000)
        assertTrue(result.residualTiltDeg <= 0.6)
    }

    @Test
    fun graphicsWithoutTextFallBackToPlainGeometry() {
        val page =
            canvas {
                color = Color(30, 120, 60)
                fillOval(200, 200, 500, 500)
                fillRect(800, 300, 400, 500)
            }
        val result = process(shoot(page))
        assertFalse(result.flattened)
        assertTrue(ProcessWarning.FLATTEN_SKIPPED in result.warnings)
    }

    @Test
    fun fourCornersCorrectPerspective() {
        val photo = shoot(textPage(), Shot(curl = 0.0, pitch = 12.0, angle = 8.0))
        val corners = listOf(NormPoint(0.1, 0.05), NormPoint(0.96, 0.13), NormPoint(0.9, 0.95), NormPoint(0.04, 0.87))
        for (flatten in listOf(true, false)) {
            val result = process(photo, EditRecipe(corners = corners.reversed(), flatten = flatten))
            assertTrue(result.image.cols() in 900..2600)
            assertTrue(flatten || !result.flattened)
            assertFalse(ProcessWarning.CORNERS_REJECTED in result.warnings)
        }
    }

    @Test
    fun brokenCornersAndCropsAreSurvived() {
        val photo = shoot(textPage())
        val line = List(4) { NormPoint(0.1 * it, 0.1 * it) }
        assertTrue(ProcessWarning.CORNERS_REJECTED in process(photo, EditRecipe(corners = line)).warnings)
        val three = listOf(NormPoint(0.0, 0.0), NormPoint(1.0, 0.0), NormPoint(1.0, 1.0))
        assertTrue(ProcessWarning.CORNERS_REJECTED in process(photo, EditRecipe(corners = three)).warnings)
        for (crop in listOf(NormRect(2.0, 2.0, 3.0, 3.0), NormRect(0.5, 0.5, 0.5, 0.5), NormRect(0.9, 0.9, 0.1, 0.1))) {
            assertTrue(process(photo, EditRecipe(crop = crop, quarterTurns = -5)).image.total() > 0)
        }
        assertTrue(process(photo, EditRecipe(fineRotation = Double.NaN, shadow = 500, contrast = -3)).image.total() > 0)
    }

    @Test
    fun slidersChangeTheResult() {
        val photo = shoot(textPage(), Shot(shade = 0.5))

        fun ink(recipe: EditRecipe): Int {
            val image = process(photo, recipe).image
            return countNonWhite(image)
        }
        val base = ink(EditRecipe())
        assertTrue(ink(EditRecipe(shadow = 0)) > base)
        assertTrue(ink(EditRecipe(shadow = 100)) < base)
        assertTrue(ink(EditRecipe(contrast = 100)) != base)
        assertTrue(ink(EditRecipe(sharpness = 0)) != base)
    }

    private fun countNonWhite(image: Mat): Int {
        val mask = Mat()
        Core.inRange(image, Scalar(0.0), Scalar(250.0), mask)
        return Core.countNonZero(mask)
    }
}
