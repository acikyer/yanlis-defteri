package com.yanlisdefteri.app.gallery

import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

private const val SIDE = 256
private const val PAPER = 220
private const val INK = 30

class BlurMeterTest {
    private fun image(
        width: Int = SIDE,
        height: Int = SIDE,
        pixel: (Int, Int) -> Int,
    ) = IntArray(width * height) { pixel(it % width, it / width) }

    // İnce dikey çizgiler yazı yerine geçer.
    private fun stripes(
        x: Int,
        ink: Int = INK,
    ) = if (x % 12 < 3) ink else PAPER

    private fun boxBlur(
        source: IntArray,
        radius: Int,
    ) = image { x, y ->
        var sum = 0
        var count = 0
        for (dy in -radius..radius) {
            for (dx in -radius..radius) {
                sum += source[(y + dy).coerceIn(0, SIDE - 1) * SIDE + (x + dx).coerceIn(0, SIDE - 1)]
                count++
            }
        }
        sum / count
    }

    private fun blurry(
        pixels: IntArray,
        width: Int = SIDE,
        height: Int = SIDE,
    ) = BlurMeter.isBlurry(pixels, width, height)

    @Test
    fun sharpEdgesAreNotBlurry() {
        assertFalse(blurry(image { x, _ -> stripes(x) }))
    }

    @Test
    fun smearedEdgesAreBlurry() {
        assertTrue(blurry(boxBlur(image { x, _ -> stripes(x) }, 5)))
    }

    @Test
    fun faintButSharpWritingIsNotBlurry() {
        assertFalse(blurry(image { x, _ -> stripes(x, ink = 150) }))
    }

    @Test
    fun blankPageWithSensorNoiseIsNotBlurry() {
        val random = Random(7)

        assertFalse(blurry(image { _, _ -> PAPER + random.nextInt(-3, 4) }))
        assertFalse(blurry(image { _, _ -> PAPER }))
    }

    @Test
    fun mostlyEmptyPageIsJudgedByItsWriting() {
        val page = image { x, y -> if (y < 64) stripes(x) else PAPER }

        assertFalse(blurry(page))
        assertTrue(blurry(boxBlur(page, 5)))
    }

    @Test
    fun imageSmallerThanOneTileIsMeasured() {
        assertFalse(blurry(image(24, 24) { x, _ -> stripes(x) }, 24, 24))
        assertFalse(blurry(intArrayOf(0), 1, 1))
    }

    @Test
    fun wrongSizeIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { BlurMeter.isBlurry(IntArray(3), 2, 2) }
    }
}
