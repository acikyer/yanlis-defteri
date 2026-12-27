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

    @Test
    fun aPaleAreaInsideAFillGrowsNoHalo() {
        val input =
            page {
                color = gray(165)
                fillRect(200, 300, 700, 340)
                color = gray(185)
                fillRect(420, 400, 200, 120)
            }
        val out = enhance(input, EditRecipe(), TEXT_HEIGHT).image
        val beside = listOf(390 to 445, 630 to 445, 505 to 370, 505 to 530).map { (x, y) -> out.patchMean(x, y, 20).toInt() }
        val inner = out.patchMean(500, 440, 40)
        assertTrue("beside=$beside inner=$inner", beside.all { it in 150..180 } && inner in 170.0..200.0)
        listOf(input, out).forEach { it.release() }
    }

    @Test
    fun smallSquaresOfOneToneComeOutAlike() {
        for ((side, gap) in listOf(40 to 6, 32 to 2, 28 to 4, 24 to 4)) {
            val squares = (0 until 35).map { Rect(200 + it % 7 * (side + gap), 300 + it / 7 * (side + gap), side, side) }
            val input =
                page {
                    color = gray(185)
                    squares.forEach { fillRect(it.x, it.y, it.width, it.height) }
                }
            val out = enhance(input, EditRecipe(), TEXT_HEIGHT).image
            val seen = squares.map { out.patchMean(it.x + side / 4, it.y + side / 4, side / 2).toInt() }
            assertTrue("side=$side seen=$seen", seen.all { it < 210 } && seen.max() - seen.min() <= 15)
            listOf(input, out).forEach { it.release() }
        }
    }

    @Test
    fun aShortRowOfSmallSquaresStays() {
        for ((side, tone) in listOf(24 to 205, 22 to 215, 20 to 222)) {
            val row = { y: Int, count: Int -> (0 until count).map { Rect(203 + it * (side + 8), y, side, side) } }
            val squares = row(301, 3) + row(451, 4)
            val input =
                page {
                    color = gray(tone)
                    squares.forEach { fillRect(it.x, it.y, it.width, it.height) }
                }
            val out = enhance(input, EditRecipe(), TEXT_HEIGHT).image
            val seen = squares.map { out.patchMean(it.x + side / 4, it.y + side / 4, side / 2).toInt() }
            assertTrue("side=$side tone=$tone seen=$seen", seen.all { it in tone - 25..tone + 15 })
            listOf(input, out).forEach { it.release() }
        }
    }

    @Test
    fun cellsOfARuledGridAndACheckerKeepTheirTone() {
        val cells = (0 until 35).map { Rect(200 + it % 7 * 54, 300 + it / 7 * 54, 54, 54) }
        val checks = (0 until 54).map { Rect(700 + it % 6 * 32, 300 + it / 6 * 32, 32, 32) }
        val input =
            page {
                color = gray(190)
                cells.forEach { cell -> fillRect(cell.x, cell.y, cell.width, cell.height) }
                checks.forEachIndexed { i, cell ->
                    color = gray(if ((i / 6 + i % 6) % 2 == 0) 215 else 190)
                    fillRect(cell.x, cell.y, cell.width, cell.height)
                }
                color = Color.BLACK
                stroke = BasicStroke(3f)
                cells.forEach { cell -> drawRect(cell.x, cell.y, cell.width, cell.height) }
            }
        val out = enhance(input, EditRecipe(), TEXT_HEIGHT).image
        val grid = cells.map { out.patchMean(it.x + 12, it.y + 12, 30).toInt() }
        assertTrue("grid=$grid", grid.all { it < 215 } && grid.max() - grid.min() <= 15)
        for (first in 0..1) {
            val same = checks.filterIndexed { i, _ -> (i / 6 + i % 6) % 2 == first }
            val seen = same.map { out.patchMean(it.x + 8, it.y + 8, 16).toInt() }
            assertTrue("seen=$seen", seen.all { it < 232 } && seen.max() - seen.min() <= 15)
        }
        listOf(input, out).forEach { it.release() }
    }

    @Test
    fun bigWhiteLettersDoNotFillWithWhite() {
        for (tone in listOf(200, 210)) {
            val input =
                page {
                    color = gray(tone)
                    fillRect(100, 260, 1000, 370)
                    color = Color.WHITE
                    font = Font(Font.SANS_SERIF, Font.PLAIN, 70)
                    drawString("36 cm", 130, 380)
                    font = Font(Font.SANS_SERIF, Font.PLAIN, 110)
                    drawString("B8O", 400, 560)
                }
            val out = enhance(input, EditRecipe(), TEXT_HEIGHT).image
            for ((x, width) in listOf(130 to 220, 400 to 230)) {
                val top = if (x == 130) 320 else 470
                val before = input.lightPixels(x, top, width, 100)
                val after = out.lightPixels(x, top, width, 100)
                assertTrue("tone=$tone before=$before after=$after", after < before * 1.25)
            }
            listOf(input, out).forEach { it.release() }
        }
    }

    @Test
    fun aBandAcrossTheWholePageStaysGray() {
        val input =
            page {
                color = gray(165)
                fillRect(0, 450, 1200, 80)
            }
        val out = enhance(input, EditRecipe(), TEXT_HEIGHT).image
        val seen = (0..5).map { out.patchMean(40 + it * 220, 470, 40).toInt() }
        assertTrue("seen=$seen", seen.all { it in 145..185 })
        listOf(input, out).forEach { it.release() }
    }
}
