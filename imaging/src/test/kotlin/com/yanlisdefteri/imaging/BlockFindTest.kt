package com.yanlisdefteri.imaging

import com.yanlisdefteri.imaging.block.Found
import com.yanlisdefteri.imaging.block.paintOf
import com.yanlisdefteri.imaging.block.questionBlock
import com.yanlisdefteri.imaging.pipeline.tidyEdges
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.opencv.core.Mat
import org.opencv.core.Point
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Graphics2D

private const val ROW = 50

private fun Graphics2D.rows(
    top: Int,
    count: Int,
    x: Int = LEFT + 10,
) {
    color = Color.BLACK
    textFont(30)
    repeat(count) { drawString(SENTENCES[it % SENTENCES.size].take(40), x, top + it * ROW) }
}

private fun find(
    page: Mat,
    top: Int,
    bottom: Int,
    right: Int = 1400,
): Found {
    val hint = listOf(Point(60.0, top.toDouble()), Point(right.toDouble(), top.toDouble()))
    val found = questionBlock(page, hint + listOf(Point(right.toDouble(), bottom.toDouble()), Point(60.0, bottom.toDouble())))
    page.release()
    return checkNotNull(found)
}

class BlockFindTest {
    @Before
    fun load() {
        checkNotNull(Engines.engine)
    }

    @Test
    fun faintStrokesBehindTheLeafDoNotCutOffTheSecondColumnOfChoices() {
        val page =
            canvas {
                rows(200, 4)
                drawString("A) Yalnız I", 100, 420)
                drawString("B) I ve II", 1000, 420)
                drawString("C) II ve III", 1000, 470)
                for (i in 0..5) fillRect(800, 150 + i * 160, 3, 30)
            }
        val box = find(page, 150, 500).box
        assertTrue("right=${box.x + box.width}", box.x + box.width > 1130)
    }

    @Test
    fun aNumberOnItsOwnLineStartsTheAskedQuestion() {
        val page =
            canvas {
                rows(100, 4)
                drawString("2.", LEFT + 10, 300)
                rows(350, 4)
            }
        val box = find(page, 265, 530).box
        assertTrue("top=${box.y}", box.y in 260..285)
    }

    @Test
    fun dashesInsideAGraphDoNotTakeTheNumberAboveThemForAPageHead() {
        val page =
            canvas {
                textFont(30)
                drawString("3.", LEFT + 10, 200)
                for (i in 0..7) fillRect(300 + i * 70, 222, 30, 3)
                rows(300, 6)
            }
        val box = find(page, 170, 600).box
        assertTrue("top=${box.y}", box.y < 185)
    }

    @Test
    fun wordsRunTogetherByASoftPhotoStayInTheQuestion() {
        val page =
            canvas {
                for (row in 0..3) {
                    val y = 200 + row * ROW
                    fillRect(LEFT + 10, y - 3, 150, 3)
                    for (i in 0..10) fillRect(LEFT + 10 + i * 14, y - 24, 4, 24)
                    rows(y, 1, 320)
                }
            }
        val box = find(page, 150, 390).box
        assertTrue("left=${box.x}", box.x <= LEFT + 10)
    }

    @Test
    fun yellowPaperIsNotTakenForPaint() {
        val page =
            canvas(paper = Color(235, 200, 140)) {
                color = Color(30, 70, 160)
                fillRect(100, 100, 900, 80)
                rows(300, 4)
            }
        val patches = paintOf(page, 22.0).patches
        page.release()
        assertEquals(1, patches.size)
        assertTrue("height=${patches[0].h}", patches[0].h < 120)
    }

    @Test
    fun theTableBesideTheBookIsNotPrinted() {
        val page =
            canvas {
                rows(200, 4)
                color = Color(25, 25, 25)
                fillRect(0, 0, 60, PAGE_HEIGHT)
            }
        val cleaned = page.clone()
        tidyEdges(cleaned, page, 30.0)
        val strip = cleaned.submat(0, PAGE_HEIGHT, 0, 60)
        assertEquals(0, inkCount(strip))
        assertTrue(inkCount(cleaned) > 100)
        listOf(strip, cleaned, page).forEach { it.release() }
    }

    @Test
    fun aLargePenRingRoundTheNumberStaysWithTheQuestion() {
        val page =
            canvas {
                rows(300, 6, 330)
                stroke = BasicStroke(3f)
                drawOval(200, 260, 100, 100)
                for (y in listOf(20, 70, 120, 170, 395, 445, 495, 545, 595, 645, 695)) fillRect(222, y, 3, 34)
            }
        val box = find(page, 250, 600, 3000).box
        assertTrue("left=${box.x}", box.x <= 201)
    }

    @Test
    fun aPictureMostlyOutsideTheHintDoesNotBringTheNeighbourIn() {
        val page =
            canvas {
                rows(100, 3)
                rows(300, 6)
                drawString("D) 12", 1000, 550)
                fillRect(800, 190, 70, 130)
            }
        val box = find(page, 265, 580).box
        assertTrue("top=${box.y}", box.y > 150)
    }
}
