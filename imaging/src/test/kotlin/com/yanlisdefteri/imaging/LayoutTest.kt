package com.yanlisdefteri.imaging

import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.imaging.ops.rotateQuarter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.opencv.core.Mat
import java.awt.Graphics2D

class LayoutTest {
    private val engine = Engines.engine

    private fun twoQuestions() =
        canvas {
            paragraph(SENTENCES.take(3), 110)
            paragraph(SENTENCES.drop(3), 640)
        }

    private fun widestRight(): Int {
        val image = java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_3BYTE_BGR)
        val graphics = image.createGraphics()
        graphics.textFont()
        val width = SENTENCES.take(3).maxOf { graphics.fontMetrics.stringWidth(it) }
        graphics.dispose()
        return LEFT + width - 4
    }

    @Test
    fun orientationIsFoundInAllFourDirections() {
        val upright = shoot(textPage(), Shot(angle = 1.0))
        for (turns in 0..3) {
            val turned = rotateQuarter(upright, turns)
            assertEquals("turned=$turns", (4 - turns) % 4, engine.detectQuarterTurns(PhotoInput(turned, 26.0)))
        }
    }

    @Test
    fun smallPrintSeenFromAfarIsTurnedTheRightWay() {
        val upright =
            canvas(4000, 3000) {
                textFont(20)
                repeat(24) { drawString(SENTENCES[it % SENTENCES.size], 1200, 700 + it * 65) }
            }
        for (turns in 0..3) {
            val turned = rotateQuarter(upright, turns)
            assertEquals("turned=$turns", (4 - turns) % 4, engine.detectQuarterTurns(PhotoInput(turned, 26.0)))
        }
    }

    private fun assertTurnedBack(upright: Mat) {
        for (turns in 0..3) {
            val turned = rotateQuarter(upright, turns)
            assertEquals("turned=$turns", (4 - turns) % 4, engine.detectQuarterTurns(PhotoInput(turned, 26.0)))
        }
    }

    private fun ruledPage(rule: Graphics2D.(String, Int) -> Unit) =
        shoot(
            canvas {
                textFont()
                SENTENCES.forEachIndexed { i, sentence ->
                    val y = 180 + i * 80
                    drawString(sentence, LEFT + 100, y)
                    rule(sentence, y)
                }
            },
            Shot(angle = 0.3, pitch = 0.0, curl = 0.0),
        )

    @Test
    fun underlinedLinesDoNotTurnThePageAround() {
        assertTurnedBack(ruledPage { sentence, y -> fillRect(LEFT + 100, y + 6, fontMetrics.stringWidth(sentence), 3) })
    }

    @Test
    fun linedPaperDoesNotTurnThePageAround() {
        assertTurnedBack(ruledPage { _, y -> fillRect(0, y + 8, PAGE_WIDTH, 2) })
    }

    @Test
    fun sidewaysCapitalsAreAtLeastLaidFlat() {
        val capitals =
            listOf("SONUÇ KAÇTIR ŞEKLİ ÇİZİNİZ", "MARMARA BÖLGESİ HARİTADA", "ÇOCUKLAR OKULA GİTTİLER")
        val page = canvas { repeat(6) { paragraph(listOf(capitals[it % 3]), 180 + it * 80) } }
        for (turns in listOf(1, 3)) {
            val got = engine.detectQuarterTurns(PhotoInput(rotateQuarter(page, turns), 26.0))
            assertEquals("turned=$turns got=$got", 1, got % 2)
        }
    }

    @Test
    fun uprightNumbersAndCapitalsAreNotTurnedAround() {
        val rows =
            listOf("12,5   3,75   0,25   7,125   9,5   14,75", "1,2,3,4,5,6,7,8,9,10,11,12,13", "SONUÇ KAÇTIR ŞEKLİ ÇİZİNİZ")
        for (text in rows) {
            for (size in listOf(30, 36, 42)) {
                val page =
                    canvas(1800, 1400) {
                        color = java.awt.Color.BLACK
                        textFont(size)
                        repeat(8) { drawString(text, 170, 200 + it * 90) }
                    }
                listOf(
                    page,
                    shoot(page),
                ).forEach { assertEquals("$text $size", 0, engine.detectQuarterTurns(PhotoInput(it, 26.0))) }
            }
        }
    }

    @Test
    fun blankImageNeedsNoTurn() {
        assertEquals(0, engine.detectQuarterTurns(PhotoInput(canvas { }, null)))
    }

    @Test
    fun separateQuestionsAreProposedSeparately() {
        val regions = engine.proposeRegions(PhotoInput(twoQuestions(), null), 0)
        assertEquals(regions.toString(), 2, regions.size)
        assertTrue(regions[0].bottom < regions[1].top)
    }

    @Test
    fun blankPageGivesOneWideBox() {
        val regions = engine.proposeRegions(PhotoInput(canvas { }, null), 0)
        assertEquals(listOf(NormRect(0.0, 0.0, 1.0, 1.0)), regions)
    }

    @Test
    fun snapNeverCutsLettersAndLeavesTheNeighbourOut() {
        // Lines of the first question sit between y=80 and y=250 of a 1100 pixel page.
        val rough = NormRect(0.1, 75.0 / PAGE_HEIGHT, 0.55, 245.0 / PAGE_HEIGHT)
        val snapped = engine.snapCrop(PhotoInput(twoQuestions(), null), 0, rough)
        val top = snapped.top * PAGE_HEIGHT
        val bottom = snapped.bottom * PAGE_HEIGHT
        assertTrue("$snapped", snapped.left * PAGE_WIDTH <= LEFT && snapped.right * PAGE_WIDTH >= widestRight())
        assertTrue("top=$top bottom=$bottom", top <= 82 && bottom >= 242 && bottom < 600)
    }

    @Test
    fun snapOfAnEmptyAreaKeepsTheRoughBox() {
        val rough = NormRect(0.6, 0.85, 0.9, 0.95)
        val snapped = engine.snapCrop(PhotoInput(twoQuestions(), null), 0, rough)
        assertEquals(rough.left, snapped.left, 0.01)
        assertEquals(rough.bottom, snapped.bottom, 0.01)
    }
}
