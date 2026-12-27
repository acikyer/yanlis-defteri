package com.yanlisdefteri.imaging

import com.yanlisdefteri.imaging.block.questionBlock
import com.yanlisdefteri.imaging.block.readSheet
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

    @Test
    fun numberedPremisesAreNotOtherQuestions() {
        for (tilt in listOf(0.0, 1.2, -1.2)) {
            for (short in listOf(0, 60)) {
                val box =
                    boxOn(Rect(100, 313, 1100, 440 - short), tilt) {
                        question("1.", 162 to "Bir sayının üç katının beş eksiği on altıdır.", 208 to "Buna göre sayı kaçtır?")
                        question(
                            "2.",
                            300 to "Bir sayının iki katı ile dört fazlası toplanıyor, buna",
                            346 to "göre verilen,",
                            392 to "1. Sayı çifttir ve üçe tam bölünebilen bir",
                            438 to "    sayıdır.",
                            484 to "2. Sayı tek sayıdır ve beşe tam bölünebilen",
                            530 to "    bir sayıdır.",
                            576 to "ifadelerinden hangileri doğrudur?",
                            640 to "A) I ve II      B) Yalnız I",
                        )
                    }
                assertTrue("tilt=$tilt short=$short $box", box.y in 215..295 && box.y + box.height > 635)
            }
        }
    }

    @Test
    fun dashedPageFrameAboveTheQuestionStaysOut() {
        val box =
            boxOn(Rect(100, 150, 1100, 430), 0.0) {
                for (i in 0..8) fillRect(760 + i * 48, 190, 30, 4)
                fillRect(738, 160, 14, 26)
                fillRect(738, 176, 4, 22)
                question("5.", 280 to "Bir kırtasiyede satılan ürünlerin fiyatları verilmiştir.", 326 to "Kalem kaç liradır?")
                drawString("A) 140      B) 150      C) 160", TEXT_LEFT, 420)
            }
        assertTrue("$box", box.y > 215)
    }

    @Test
    fun gutterShadowBesideASharpQuestionIsNotAWord() {
        val page =
            canvas {
                color = Color.BLACK
                textFont(30)
                question("4.", 240 to "Bir kırtasiyede satılan ürünlerin fiyatları verilmiştir.", 286 to "Kalem kaç liradır?")
                for (y in listOf(240, 286)) {
                    fillRect(6, y - 20, 96, 3)
                    for (i in 0..9) fillRect(6 + i * 10, y - 20, 3, 20)
                }
            }
        val outline = listOf(Point(5.0, 180.0), Point(1190.0, 180.0), Point(1190.0, 400.0), Point(5.0, 400.0))
        val letters = readSheet(page, outline).letters
        page.release()
        assertTrue("$letters", letters.size > 50 && letters.none { it.x < 100 })
    }
}
