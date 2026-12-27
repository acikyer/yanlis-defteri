package com.yanlisdefteri.imaging

import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.toGray
import com.yanlisdefteri.imaging.page.slants
import com.yanlisdefteri.imaging.text.LineLinker
import com.yanlisdefteri.imaging.text.glyphsOf
import org.junit.Assert.assertEquals
import org.junit.Test
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc
import java.awt.Color
import java.awt.Font
import kotlin.math.tan

private const val WIDE = 900
private const val HIGH = 420

class SlantTest {
    /** Median measured shear of upright print that was slanted by [degrees] on paper of the given [gray]. */
    private fun measured(
        degrees: Double,
        gray: Int,
    ): Double {
        Engines.engine
        val page =
            canvas(WIDE, HIGH, Color(gray, gray, gray)) {
                font = Font(Font.SANS_SERIF, Font.PLAIN, 24)
                SENTENCES.forEachIndexed { i, line -> drawString(line, 110, 60 + 50 * i) }
            }
        val shear = tan(Math.toRadians(degrees))
        val matrix = Mat(2, 3, CvType.CV_64F)
        // positive shear leans the top to the right, as italic print does
        matrix.put(0, 0, 1.0, -shear, shear * HIGH / 2, 0.0, 1.0, 0.0)
        val bent = Mat()
        val paper = Scalar(gray.toDouble(), gray.toDouble(), gray.toDouble())
        Imgproc.warpAffine(page, bent, matrix, page.size(), Imgproc.INTER_CUBIC, 0, paper)
        val flat = toGray(bent)
        val glyphs = glyphsOf(flat)
        val found = slants(flat.bytes(), WIDE, glyphs, LineLinker(glyphs).link())
        listOf(page, matrix, bent, flat).forEach { it.release() }
        return found.map { it.shear }.sorted()[found.size / 2]
    }

    @Test
    fun slantedStrokesAreMeasuredOnWhiteAndShadedPaper() {
        for (gray in intArrayOf(255, 180)) {
            for (degrees in doubleArrayOf(-18.0, -6.0, 12.0)) {
                assertEquals("$degrees derece, kâğıt $gray", tan(Math.toRadians(degrees)), measured(degrees, gray), 0.03)
            }
        }
    }
}
