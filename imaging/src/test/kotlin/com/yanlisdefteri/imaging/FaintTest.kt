package com.yanlisdefteri.imaging

import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.imaging.enhance.enhance
import org.junit.Assert.assertTrue
import org.junit.Test
import org.opencv.core.Mat
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D

private const val TEXT = 25.0
private val TONES = listOf(190, 205, 225)

private fun cleaned(draw: Graphics2D.() -> Unit): Mat {
    checkNotNull(Engines.engine)
    val page =
        canvas(1200, 700) {
            paragraph(SENTENCES.take(3), 110, 80)
            draw()
        }
    return enhance(page, EditRecipe(), TEXT).image
}

/** Pixels of the region that are visibly not paper. */
private fun marked(
    image: Mat,
    x: Int,
    y: Int,
    width: Int,
    height: Int,
): Int {
    val part = image.submat(y, y + height, x, x + width).clone()
    val count =
        if (part.channels() == 1) {
            val data = ByteArray(width * height)
            part.get(0, 0, data)
            data.count { (it.toInt() and 0xff) < 240 }
        } else {
            countPixels(part) { b, g, r -> minOf(b, g, r) < 240 }
        }
    part.release()
    return count
}

class FaintTest {
    @Test
    fun grayFillsStayGray() {
        val out =
            cleaned {
                TONES.forEachIndexed { i, tone ->
                    color = Color(tone, tone, tone)
                    fillRect(100 + i * 350, 350, 250, 200)
                    color = Color.BLACK
                    stroke = BasicStroke(3f)
                    if (i == 1) drawRect(100 + i * 350, 350, 250, 200)
                }
            }
        TONES.forEachIndexed { i, tone ->
            val count = marked(out, 130 + i * 350, 380, 190, 140)
            assertTrue("tone=$tone marked=$count", count > 25_000)
        }
        val blank = marked(out, 0, 600, 1200, 100)
        assertTrue("blank=$blank", blank == 0)
    }

    @Test
    fun squaredPaperKeepsItsGrid() {
        val out =
            cleaned {
                color = Color(215, 215, 215)
                stroke = BasicStroke(2f)
                for (x in 100..1100 step 50) drawLine(x, 300, x, 650)
                for (y in 300..650 step 50) drawLine(100, y, 1100, y)
            }
        val count = marked(out, 120, 390, 960, 20)
        assertTrue("marked=$count", count > 600)
    }

    @Test
    fun lightGrayPrintStays() {
        val out =
            cleaned {
                color = Color(205, 205, 205)
                font = Font(Font.SANS_SERIF, Font.PLAIN, 34)
                drawString(SENTENCES[3], 110, 450)
            }
        val count = marked(out, 100, 415, 900, 50)
        assertTrue("marked=$count", count > 2000)
    }

    @Test
    fun thinPastelLineAndRingStay() {
        val out =
            cleaned {
                stroke = BasicStroke(3f)
                color = Color(255, 195, 210)
                drawLine(100, 400, 1100, 400)
                color = Color(180, 225, 255)
                drawOval(500, 450, 200, 200)
            }
        val line = marked(out, 200, 390, 800, 20)
        val ring = marked(out, 480, 440, 240, 230)
        assertTrue("line=$line ring=$ring", line > 1200 && ring > 900)
    }
}
