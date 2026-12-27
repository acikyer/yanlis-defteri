package com.yanlisdefteri.imaging

import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.imaging.enhance.NORM
import com.yanlisdefteri.imaging.enhance.enhance
import com.yanlisdefteri.imaging.enhance.fillMask
import com.yanlisdefteri.imaging.enhance.keepFaint
import com.yanlisdefteri.imaging.enhance.strokeMask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import kotlin.math.abs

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

/** Mean blue, green and red of a patch; a gray image gives one value. */
private fun tone(
    image: Mat,
    x: Int,
    y: Int,
    side: Int = 40,
): DoubleArray {
    val part = image.submat(y, y + side, x, x + side)
    val mean = Core.mean(part).`val`
    part.release()
    return mean.copyOf(image.channels())
}

private fun grid(boxes: Int): Mat =
    canvas(1600, 2200) {
        repeat(boxes) { i ->
            val gray = if (i % 2 == 0) 165 else 215
            color = Color(gray, gray, gray)
            fillRect(80 + i % 10 * 150, 80 + i / 10 * 170, 100, 100)
        }
    }

private fun millis(page: Mat): Long {
    val start = System.nanoTime()
    val fills = fillMask(page, TEXT)
    val toned = page.clone()
    val strokes = Mat.zeros(page.size(), CvType.CV_8U)
    keepFaint(toned, page, strokes, fills)
    val taken = (System.nanoTime() - start) / 1_000_000
    listOf(toned, strokes).forEach { it.release() }
    fills.release()
    return taken
}

class FaintTest {
    @Test
    fun neighbouringFillsKeepTheirOrder() {
        val tones = listOf(165, 140, 215, 190)
        val out =
            cleaned {
                tones.forEachIndexed { i, gray ->
                    color = Color(gray, gray, gray)
                    fillRect(100 + i / 2 * 500 + i % 2 * 200, 350, 200, 200)
                }
            }
        val seen = tones.indices.map { tone(out, 180 + it / 2 * 500 + it % 2 * 200, 430)[0] }
        assertTrue("seen=$seen", seen[0] - seen[1] > 12 && seen[2] - seen[3] > 12)
    }

    @Test
    fun aBoxInsideABoxKeepsItsColour() {
        val out =
            cleaned {
                color = Color(255, 215, 170)
                fillRect(200, 300, 700, 350)
                color = Color(120, 170, 255)
                fillRect(400, 380, 300, 180)
            }
        val (blue, _, red) = tone(out, 530, 450)
        val (outerBlue, _, outerRed) = tone(out, 250, 450)
        assertTrue("inner b=$blue r=$red", blue - red > 80)
        assertTrue("outer b=$outerBlue r=$outerRed", outerRed - outerBlue > 40)
    }

    @Test
    fun manyFillsCostNoFullPageEach() {
        checkNotNull(Engines.engine)
        val few = grid(4)
        val many = grid(120)
        millis(few)
        val base = millis(few)
        val taken = millis(many)
        assertTrue("few=$base many=$taken", taken < 5 * base + 200)
        val page = enhance(many, EditRecipe(), TEXT).image
        for (i in 0 until 120) {
            val expected = if (i % 2 == 0) 165.0 else 215.0
            val seen = tone(page, 110 + i % 10 * 150, 110 + i / 10 * 170)[0]
            assertTrue("box=$i seen=$seen", abs(seen - expected) < 20)
        }
        listOf(few, many, page).forEach { it.release() }
    }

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
    fun softBitsOfTheOtherSideAreNotKeptButALoneGrayLabelIs() {
        checkNotNull(Engines.engine)
        val page =
            canvas(1200, 700, paper = Color(NORM, NORM, NORM)) {
                val bits = (0..5).map { 150 + it * 90 }
                for ((width, gray) in listOf(12f to 180, 7f to 157)) {
                    stroke = BasicStroke(width)
                    color = Color(gray, gray, gray)
                    bits.forEach { drawLine(it, 350, it + 5, 357) }
                }
                font = Font(Font.SANS_SERIF, Font.PLAIN, 34)
                drawString("B", 900, 450)
            }
        val strokes = strokeMask(page, TEXT)
        val bits = strokes.submat(320, 400, 100, 800)
        val label = strokes.submat(410, 460, 890, 940)
        assertEquals(0, Core.countNonZero(bits))
        assertTrue(Core.countNonZero(label) > 100)
        listOf(bits, label, strokes, page).forEach { it.release() }
    }

    @Test
    fun paleLabelsAndADashedCircleStayInASoftPhoto() {
        checkNotNull(Engines.engine)
        val page =
            canvas(1200, 700) {
                paragraph(SENTENCES.take(3), 110, 80)
                color = Color(195, 195, 195)
                font = Font(Font.SANS_SERIF, Font.PLAIN, 34)
                listOf("A", "5", "12", "cm").forEachIndexed { i, text -> drawString(text, 150 + i * 120, 400) }
                stroke = BasicStroke(3f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, floatArrayOf(14f, 8f), 0f)
                drawOval(800, 330, 160, 160)
            }
        Imgproc.GaussianBlur(page, page, Size(0.0, 0.0), 0.8)
        val out = enhance(page, EditRecipe(), TEXT).image
        val labels = (0..3).map { marked(out, 145 + it * 120, 370, 60, 36) }
        val circle = marked(out, 790, 320, 180, 180)
        assertTrue("labels=$labels circle=$circle", labels.all { it > 80 } && circle > 500)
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
