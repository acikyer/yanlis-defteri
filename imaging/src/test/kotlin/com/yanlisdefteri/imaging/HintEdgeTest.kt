package com.yanlisdefteri.imaging

import com.yanlisdefteri.imaging.block.questionBlock
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.opencv.core.Point
import org.opencv.core.Rect
import java.awt.Color
import java.awt.Graphics2D

private fun Graphics2D.stem(x: Int) {
    color = Color.BLACK
    textFont(30)
    repeat(5) { drawString(SENTENCES[it].take(40), x, 350 + it * 50) }
}

private fun boxFrom(
    left: Int,
    draw: Graphics2D.() -> Unit,
): Rect {
    val page = canvas(draw = draw)
    val corners = listOf(Point(left.toDouble(), 270.0), Point(1400.0, 270.0))
    val found = questionBlock(page, corners + listOf(Point(1400.0, 580.0), Point(left.toDouble(), 580.0)))
    page.release()
    return checkNotNull(found).box
}

class HintEdgeTest {
    @Before
    fun load() {
        checkNotNull(Engines.engine)
    }

    @Test
    fun aNumberOnItsOwnLineLeftOfTheHintIsTaken() {
        val box =
            boxFrom(360) {
                stem(300)
                drawString("2.", 300, 300)
            }
        assertTrue("$box", box.x <= 302 && box.y <= 280)
    }

    @Test
    fun aBadgeWhoseCentreIsLeftOfTheHintIsTakenWhole() {
        val box =
            boxFrom(295) {
                stem(300)
                fillOval(215, 318, 54, 54)
            }
        assertTrue("$box", box.x <= 216)
    }

    @Test
    fun theMarksBeyondTheColumnRuleStayOut() {
        val box =
            boxFrom(850) {
                stem(800)
                fillRect(765, 100, 3, 800)
                textFont(30)
                drawString("5.", 735, 300)
                fillOval(700, 318, 54, 54)
            }
        assertTrue("$box", box.x > 768)
    }
}
