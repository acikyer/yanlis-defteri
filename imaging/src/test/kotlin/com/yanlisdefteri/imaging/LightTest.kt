package com.yanlisdefteri.imaging

import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.imaging.enhance.enhance
import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.toGray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.exp

private const val TEXT_HEIGHT = 25.0
private const val WIDTH = 1200
private const val HEIGHT = 700
private const val SIGMA = 2.8
private const val BAR = 14
private const val GAP = 9
private const val DOT = 4

private fun page(): Mat {
    checkNotNull(Engines.engine)
    return canvas(WIDTH, HEIGHT) { paragraph(SENTENCES, 110, 80) }
}

private fun cleaned(photo: Mat): Mat = enhance(photo, EditRecipe(), TEXT_HEIGHT).image

private fun darkShare(image: Mat): Double {
    val gray = if (image.channels() == 1) image.clone() else toGray(image)
    val pixels = gray.bytes()
    gray.release()
    return pixels.count { (it.toInt() and 0xff) < 160 }.toDouble() / pixels.size
}

/** A hand shaped shadow: everything right of a slanted, slightly soft edge gets [left] of the light. */
private fun castShadow(
    image: Mat,
    left: Double,
) {
    val data = image.bytes()
    for (i in data.indices) {
        val x = i / 3 % image.cols()
        val y = i / 3 / image.cols()
        val edge = x - (WIDTH * 0.45 + y * 0.4)
        val gain = 1 - (1 - left) / (1 + exp(-edge / 4))
        data[i] = ((data[i].toInt() and 0xff) * gain * 0.85).toInt().toByte()
    }
    image.put(0, 0, data)
}

class LightTest {
    @Test
    fun dotsAndAccentsSurviveABlurredPhoto() {
        checkNotNull(Engines.engine)
        val source =
            canvas(WIDTH, 300) {
                for (i in 0 until 20) {
                    fillRect(80 + i * 50, 120, BAR, 28)
                    fillOval(80 + i * 50, 120 - DOT - GAP, DOT, DOT)
                }
            }
        Imgproc.GaussianBlur(source, source, Size(0.0, 0.0), SIGMA)
        assertEquals(40, inkCount(cleaned(source), 4))
    }

    @Test
    fun paleBoxHalfInShadowKeepsItsColourOnBothSides() {
        checkNotNull(Engines.engine)
        val source =
            canvas(WIDTH, HEIGHT) {
                paragraph(SENTENCES.take(3), 110, 80)
                color = java.awt.Color(205, 240, 195)
                fillRect(150, 380, 900, 180)
            }
        castShadow(source, 0.45)
        val out = cleaned(source)
        for (left in listOf(250, 850)) {
            val part = out.submat(420, 520, left, left + 100)
            val green = countPixels(part) { b, g, r -> g - b > 15 && g - r > 10 }
            assertTrue("x=$left green=$green", green > 5000)
        }
    }

    private fun assertSamePrint(
        photo: Mat,
        expected: Double,
    ) {
        val share = darkShare(cleaned(photo))
        assertTrue("expected=$expected got=$share", share > 0.7 * expected && share < 1.3 * expected)
    }

    @Test
    fun warmLampDoesNotEmptyThePage() {
        val source = page()
        val expected = darkShare(cleaned(source))
        Core.multiply(source, Scalar(0.64 * 0.8, 0.91 * 0.8, 0.8), source)
        assertSamePrint(source, expected)
    }

    @Test
    fun creamPaperInDimLightKeepsItsPrint() {
        val source = page()
        val expected = darkShare(cleaned(source))
        Core.multiply(source, Scalar(0.25, 0.34, 0.4), source)
        assertSamePrint(source, expected)
    }

    @Test
    fun edgeOfACastShadowLeavesNoStain() {
        val source = page()
        val expected = darkShare(cleaned(source))
        castShadow(source, 0.45)
        val out = cleaned(source)
        assertSamePrint(source, expected)
        val blank = out.submat(HEIGHT - 80, HEIGHT, 0, WIDTH)
        assertEquals(0.0, darkShare(blank), 0.001)
    }
}
