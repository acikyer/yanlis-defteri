package com.yanlisdefteri.imaging

import com.yanlisdefteri.core.edit.NormRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
            val turned =
                com.yanlisdefteri.imaging.ops
                    .rotateQuarter(upright, turns)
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
            val turned =
                com.yanlisdefteri.imaging.ops
                    .rotateQuarter(upright, turns)
            assertEquals("turned=$turns", (4 - turns) % 4, engine.detectQuarterTurns(PhotoInput(turned, 26.0)))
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
