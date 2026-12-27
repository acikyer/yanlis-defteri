package com.yanlisdefteri.imaging

import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.imaging.enhance.enhance
import org.junit.Assert.assertTrue
import org.junit.Test
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.Rect
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D

private const val TEXT_HEIGHT = 25.0

private fun gray(value: Int) = Color(value, value, value)

private fun page(draw: Graphics2D.() -> Unit): Mat {
    checkNotNull(Engines.engine)
    return canvas(1200, 700) {
        paragraph(SENTENCES.take(3), 110, 80)
        draw()
    }
}

private fun Mat.patchMean(
    x: Int,
    y: Int,
    side: Int,
): Double {
    val part = submat(y, y + side, x, x + side)
    val mean = Core.mean(part).`val`[0]
    part.release()
    return mean
}

private fun Mat.lightPixels(
    x: Int,
    y: Int,
    width: Int,
    height: Int,
): Int {
    val part = submat(y, y + height, x, x + width).clone()
    val data = ByteArray(width * height * part.channels())
    part.get(0, 0, data)
    val channels = part.channels()
    part.release()
    return (0 until width * height).count { (data[it * channels].toInt() and 0xff) > 215 }
}

class FillPrintTest {
    @Test
    fun whitePrintOnAGrayBandStaysWhite() {
        for (tone in listOf(165, 185)) {
            val input =
                page {
                    color = gray(tone)
                    fillRect(200, 300, 600, 80)
                    fillRect(200, 420, 600, 220)
                    color = Color.WHITE
                    font = Font(Font.SANS_SERIF, Font.PLAIN, 32)
                    drawString("Uzunluk 24 cm", 230, 352)
                    font = Font(Font.SANS_SERIF, Font.PLAIN, 50)
                    drawString("36", 400, 540)
                }
            val out = enhance(input, EditRecipe(), TEXT_HEIGHT).image
            for ((x, y) in listOf(220 to 310, 380 to 490)) {
                val before = input.lightPixels(x, y, 250, 60)
                val after = out.lightPixels(x, y, 250, 60)
                assertTrue("tone=$tone before=$before after=$after", after > before * 0.85 && after < before * 1.25)
            }
            val band = out.patchMean(650, 320, 40)
            assertTrue("tone=$tone band=$band", band > tone - 20 && band < tone + 20)
            listOf(input, out).forEach { it.release() }
        }
    }

    @Test
    fun lighterRuleOnAFillStays() {
        val input =
            page {
                color = gray(200)
                fillRect(200, 300, 700, 300)
                color = gray(230)
                stroke = BasicStroke(3f)
                drawLine(250, 450, 850, 450)
            }
        val out = enhance(input, EditRecipe(), TEXT_HEIGHT).image
        val fill = out.patchMean(500, 370, 30)
        val line = out.patchMean(500, 449, 3)
        assertTrue("fill=$fill line=$line", fill < 215 && line - fill > 18)
        listOf(input, out).forEach { it.release() }
    }

    @Test
    fun packedSquaresAllStayGray() {
        val squares = (0 until 35).map { Rect(200 + it % 7 * 56, 300 + it / 7 * 56, 52, 52) }
        val columns = (0 until 9).map { Rect(200 + it * 46, 300, 40, 280) }
        for (shapes in listOf(squares, columns)) {
            val input =
                page {
                    color = gray(185)
                    shapes.forEach { fillRect(it.x, it.y, it.width, it.height) }
                }
            val out = enhance(input, EditRecipe(), TEXT_HEIGHT).image
            val seen = shapes.map { out.patchMean(it.x + 10, it.y + 10, 20).toInt() }
            assertTrue("seen=$seen", seen.all { it < 210 })
            listOf(input, out).forEach { it.release() }
        }
    }
}
