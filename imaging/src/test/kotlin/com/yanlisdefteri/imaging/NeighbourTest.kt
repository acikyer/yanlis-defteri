package com.yanlisdefteri.imaging

import com.yanlisdefteri.imaging.block.questionBlock
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.opencv.core.Point
import org.opencv.core.Rect
import java.awt.Color
import java.awt.Graphics2D

private const val TEXT_LEFT = 170
private const val NUMBER_LEFT = 120

private fun Graphics2D.question(
    number: String,
    vararg lines: Pair<Int, String>,
) {
    drawString(number, NUMBER_LEFT, lines.first().first)
    lines.forEach { (y, text) -> drawString(text, TEXT_LEFT, y) }
}

private fun boxOn(
    hint: Rect,
    tilt: Double,
    draw: Graphics2D.() -> Unit,
): Rect {
    val page =
        canvas {
            color = Color.BLACK
            textFont(30)
            rotate(Math.toRadians(tilt), hint.x.toDouble(), hint.y.toDouble())
            draw()
        }
    val right = (hint.x + hint.width).toDouble()
    val bottom = (hint.y + hint.height).toDouble()
    val corners = listOf(Point(hint.x.toDouble(), hint.y.toDouble()), Point(right, hint.y.toDouble()))
    val found = questionBlock(page, corners + listOf(Point(right, bottom), Point(hint.x.toDouble(), bottom)))
    page.release()
    return checkNotNull(found).box
}

class NeighbourTest {
    @Before
    fun load() {
        checkNotNull(Engines.engine)
    }

    @Test
    fun choicesJustBelowTheHintStayWithTheirQuestion() {
        for (tilt in listOf(0.0, 1.0)) {
            val box =
                boxOn(Rect(120, 180, 1100, 520), tilt) {
                    question(
                        "1.",
                        220 to "Bir sayının üç katının beş eksiği on altıdır.",
                        266 to "Aynı sayının iki katı ile dört fazlası toplanıyor.",
                        312 to "Elde edilen toplam x ile gösteriliyor.",
                        660 to "Buna göre x kaçtır?",
                    )
                    listOf("A) 12", "B) 18", "C) 24").forEachIndexed { i, text -> drawString(text, TEXT_LEFT + i * 300, 730) }
                    question("2.", 800 to "Aşağıdaki ifadelerden hangisi doğrudur?", 846 to "Doğru olanı bulunuz.")
                }
            assertTrue("tilt=$tilt $box", box.y < 215 && box.y + box.height in 725..785)
        }
    }

    @Test
    fun lastLineOfTheQuestionAboveDoesNotBringItIn() {
        val endings =
            listOf(
                "A) Evet      B) Hayır",
                "A) 12  B) 18  C) 24  D) 30",
                "kaç tanedir, yazınız?",
            )
        for (ending in endings) {
            for (tilt in listOf(0.0, 1.0)) {
                val box =
                    boxOn(Rect(150, 250, 1000, 400), tilt) {
                        question("1.", 220 to "Yukarıdaki sayılardan asal olanlar", 280 to ending)
                        question(
                            "2.",
                            440 to "Bir sayının üç katının beş eksiği on altıdır.",
                            486 to "Aynı sayının iki katı ile dört fazlası toplanıyor.",
                            532 to "Buna göre toplam kaçtır?",
                        )
                    }
                assertTrue("$ending tilt=$tilt $box", box.y > 300 && box.y + box.height > 530)
            }
        }
    }
}
