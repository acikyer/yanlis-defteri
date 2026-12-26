package com.yanlisdefteri.imaging

import com.yanlisdefteri.core.edit.EditRecipe
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.BasicStroke
import java.awt.Color

private val BLUE_INK = Color(30, 60, 200)
private val RED_INK = Color(210, 30, 40)

class PenEraseTest {
    private val engine = Engines.engine

    private fun process(
        page: org.opencv.core.Mat,
        erase: Boolean = true,
    ) = engine.process(PhotoInput(shoot(page), 26.0), EditRecipe(erasePen = erase))

    private fun written(marks: java.awt.Graphics2D.() -> Unit) =
        canvas {
            paragraph(SENTENCES, 110)
            paragraph(SENTENCES.take(4), 590)
            mathLine(940)
            marks()
        }

    @Test
    fun freehandColouredLinesAreErased() {
        val page =
            written {
                scribble(BLUE_INK, 200, 820, 700)
                scribble(RED_INK, 950, 800, 400)
            }
        val kept = process(page, erase = false)
        val erased = process(page)
        assertTrue("before=${bluePixels(kept.image)}", bluePixels(kept.image) > 1500)
        assertTrue("blue=${bluePixels(erased.image)}", bluePixels(erased.image) < bluePixels(kept.image) / 20)
        assertTrue("red=${redPixels(erased.image)}", redPixels(erased.image) < 100)
    }

    @Test
    fun printUnderTheStrokeSurvives() {
        val clean = written { }
        val crossed = written { scribble(BLUE_INK, 150, 225, 800) }
        val expected = inkCount(process(clean).image)
        val found = inkCount(process(crossed).image)
        assertTrue("expected=$expected found=$found", found >= expected * 0.98)
    }

    @Test
    fun markedOptionIsNotTouched() {
        val page =
            written {
                color = BLUE_INK
                stroke = BasicStroke(4f)
                drawOval(LEFT - 14, 900, 66, 56)
            }
        val result = process(page)
        assertTrue("blue=${bluePixels(result.image)}", bluePixels(result.image) > 300)
    }

    @Test
    fun printedColouredShapesStay() {
        val kept = process(figurePage(), erase = false)
        val erased = process(figurePage())
        val before = redPixels(kept.image)
        assertTrue("before=$before after=${redPixels(erased.image)}", redPixels(erased.image) > before * 0.97)
    }

    @Test
    fun straightColouredRulesStay() {
        val page =
            written {
                color = BLUE_INK
                stroke = BasicStroke(4f)
                drawLine(LEFT, 850, 1200, 850)
            }
        val result = process(page)
        assertTrue("blue=${bluePixels(result.image)}", bluePixels(result.image) > 2000)
    }
}

private val PRINT_INKS = listOf(Color(30, 60, 200), Color(210, 30, 40), Color(20, 130, 60))

/** Thin printed figures next to the text: a circle, a triangle, a parabola and a sine graph. */
private fun thinFigures(
    ink: Color,
    width: Float,
) = canvas {
    paragraph(SENTENCES.take(3), 110)
    color = ink
    stroke = BasicStroke(width)
    drawOval(150, 330, 200, 200)
    drawPolygon(intArrayOf(450, 700, 560), intArrayOf(530, 530, 340), 3)
    val xs = IntArray(61) { 800 + it * 4 }
    drawPolyline(xs, IntArray(61) { 530 - (it - 30) * (it - 30) / 5 }, 61)
    val wave = IntArray(101) { 200 + it * 9 }
    drawPolyline(wave, IntArray(101) { 320 - (Math.sin(it * 0.25) * 30).toInt() }, 101)
    paragraph(SENTENCES.drop(3), 600)
}

class PrintedFigureTest {
    private val engine = Engines.engine

    @Test
    fun thinColouredFiguresSurvivePenErasing() {
        for (ink in PRINT_INKS) {
            for (width in listOf(2f, 3f, 5f)) {
                val photo = PhotoInput(shoot(thinFigures(ink, width)), 26.0)
                val kept = engine.process(photo, EditRecipe(erasePen = false))
                val erased = engine.process(photo, EditRecipe())
                val before = colouredPixels(kept.image)
                val after = colouredPixels(erased.image)
                assertTrue("$ink width=$width before=$before after=$after", before > 500 && after >= before * 0.96)
            }
        }
    }

    private fun colouredPixels(image: org.opencv.core.Mat) =
        countPixels(image) { b, g, r -> maxOf(b, g, r) - minOf(b, g, r) > 60 }
}
