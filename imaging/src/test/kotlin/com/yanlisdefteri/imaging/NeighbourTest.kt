package com.yanlisdefteri.imaging

import com.yanlisdefteri.imaging.block.questionBlock
import com.yanlisdefteri.imaging.block.readSheet
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.opencv.core.Point
import org.opencv.core.Rect
import java.awt.BasicStroke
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

private enum class Emblem { SQUARE, RING, DOT }

/** A question number set in a shape, hanging left of the line whose baseline is [y]. */
private fun Graphics2D.emblem(
    kind: Emblem,
    y: Int,
) {
    color = Color.BLACK
    stroke = BasicStroke(3f)
    when (kind) {
        Emblem.SQUARE -> fillRect(80, y - 40, 75, 60)
        Emblem.RING -> drawOval(90, y - 39, 60, 60)
        Emblem.DOT -> fillOval(90, y - 39, 60, 60)
    }
    color = if (kind == Emblem.RING) Color.BLACK else Color.WHITE
    drawString("2", 111, y)
    color = Color.BLACK
}

private fun Graphics2D.above(last: Int) {
    question("1.", last - 92 to "Yukarıdaki sayılardan asal olanların toplamı", last - 46 to "kaç tanedir, bulup yazınız?")
    drawString("Sonucu aşağıdaki boşluğa açıkça yazınız.", TEXT_LEFT, last)
}

private fun Graphics2D.lines(vararg lines: Pair<Int, String>) = lines.forEach { (y, text) -> drawString(text, TEXT_LEFT, y) }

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
    fun aStripAtThePageSideDoesNotTieTheQuestionAbove() {
        val box =
            boxOn(Rect(120, 330, 1100, 420), 0.0) {
                lines(120 to "Yukarıdaki sayılardan asal olanların toplamı", 166 to "kaç tanedir, bulup yazınız?")
                lines(212 to "Sonucu aşağıdaki boşluğa açıkça yazınız.")
                listOf(140, 190, 240, 290, 340, 390).forEach { drawString("H", 125, it) }
                question("2.", 400 to "Bir sayının üç katının beş eksiği on altıdır.", 446 to "Buna göre bu sayı kaçtır?")
                lines(
                    492 to "Aynı sayının iki katı ile dört fazlası toplanıyor.",
                    538 to "Elde edilen toplam x ile gösteriliyor.",
                )
                fillRect(300, 570, 400, 150)
            }
        assertTrue("$box", box.y > 230 && box.y + box.height > 710)
    }

    @Test
    fun twoHeldLinesOfTheQuestionBelowDoNotJoin() {
        val below =
            listOf(
                "Bir torbada beş kırmızı ve üç mavi top",
                "vardır. Rastgele çekilen bir topun mavi",
                "olma olasılığı hangisidir, bulup",
            )
        for (number in listOf("2.", "")) {
            val box =
                boxOn(Rect(100, 90, 1100, 280), 0.0) {
                    question(
                        "1.",
                        130 to "Bir sayının üç katının beş eksiği on",
                        176 to "altıdır. Aynı sayının iki katı ile",
                        222 to "dört fazlası kaçtır?",
                    )
                    question(number, *(0..6).map { 312 + it * 46 to below[it % 3] }.toTypedArray())
                }
            assertTrue("$number $box", box.y + box.height < 260)
        }
    }

    @Test
    fun textUnderAFigureStaysThoughMoreRowsFollowIt() {
        for (number in listOf("", "1.")) {
            val box =
                boxOn(Rect(120, 180, 1100, 480), 0.0) {
                    fillPolygon(intArrayOf(300, 700, 500), intArrayOf(500, 500, 200), 3)
                    drawString(number, NUMBER_LEFT, 590)
                    lines(590 to "Şekildeki üçgenin alanı kaç birimkaredir?", 636 to "A) 12      B) 18      C) 24      D) 30")
                    lines(690 to "Bir torbada beş kırmızı ve üç mavi top", 736 to "vardır. Rastgele çekilen bir topun mavi")
                    lines(782 to "olma olasılığı aşağıdakilerden hangisidir,", 828 to "bulup yazınız.")
                }
            assertTrue("$number $box", box.y < 210 && box.y + box.height > 630)
        }
    }

    @Test
    fun heldLinesOfTheQuestionUnderAFigureDoNotJoinAShortQuestion() {
        val below = listOf("Bir torbada beş kırmızı ve üç mavi top", "vardır. Rastgele çekilen bir topun mavi")
        val beside = listOf(240 to "Yandaki üçgenin", 286 to "alanı kaç", 332 to "birimkaredir?")
        for (text in listOf(beside, listOf(240 to "x = ?"), listOf(240 to ""))) {
            val box =
                boxOn(Rect(100, 180, 1100, 448), 0.0) {
                    question("1.", *text.toTypedArray())
                    drawPolygon(intArrayOf(700, 1100, 900), intArrayOf(500, 500, 200), 3)
                    question("2.", *(0..5).map { 590 + it * 46 to below[it % 2] }.toTypedArray())
                }
            assertTrue("$text $box", box.y + box.height < 560)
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
        assertTrue("$letters", letters.size > 40 && letters.none { it.x < 100 })
    }

    @Test
    fun aBadgeNumberKeepsTheQuestionAboveOut() {
        val failed = mutableListOf<String>()
        for ((kind, gap) in listOf(Emblem.SQUARE to 80, Emblem.SQUARE to 70, Emblem.RING to 70, Emblem.DOT to 70)) {
            for (tilt in listOf(0.0, 1.2, -1.2)) {
                val box =
                    boxOn(Rect(70, 320, 1100, 230), tilt) {
                        above(350 - gap)
                        emblem(kind, 350)
                        lines(
                            350 to "Bir sayının üç katının beş eksiği on altıdır.",
                            396 to "Aynı sayının iki katı ile dört fazlası toplanıyor.",
                            442 to "Elde edilen toplam x ile gösteriliyor, buna",
                            488 to "göre x sayısı kaçtır?",
                        )
                        drawString("A) 12      B) 18      C) 24", TEXT_LEFT, 534)
                    }
                // the tilt turns the page about the hint corner, so the left side moves by up to 2 px
                if (box.y !in 290..335 || box.y + box.height < 532) failed += "$kind tilt=$tilt $box"
            }
        }
        assertTrue(failed.toString(), failed.isEmpty())
    }

    @Test
    fun circledPremisesDoNotSplitTheQuestion() {
        for (tilt in listOf(0.0, 1.2, -1.2)) {
            for (short in listOf(0, 60)) {
                val box =
                    boxOn(Rect(100, 313, 1100, 440 - short), tilt) {
                        question(
                            "2.",
                            300 to "Bir sayının iki katı ile dört fazlası toplanıyor, buna",
                            346 to "göre verilen aşağıdaki ifadeler inceleniyor:",
                        )
                        stroke = BasicStroke(3f)
                        listOf(420, 530).forEachIndexed { i, y ->
                            drawOval(TEXT_LEFT, y - 32, 44, 44)
                            drawString("${i + 1}", TEXT_LEFT + 14, y)
                            drawString("Sayı çifttir ve üçe tam bölünebilen bir", TEXT_LEFT + 60, y)
                            drawString("sayıdır.", TEXT_LEFT + 60, y + 46)
                        }
                        lines(640 to "ifadelerinden hangileri doğrudur?", 700 to "A) I ve II      B) Yalnız I")
                    }
                assertTrue("tilt=$tilt short=$short $box", box.y < 295 && box.y + box.height > 695)
            }
        }
    }

    @Test
    fun squaresAndCirclesOfAFigureDoNotSplitTheQuestion() {
        for (tilt in listOf(0.0, 1.2, -1.2)) {
            for (left in listOf(TEXT_LEFT, 420)) {
                val box =
                    boxOn(Rect(100, 190, 1100, 500), tilt) {
                        question("2.", 220 to "Aşağıdaki şekilde verilen kare ve daireler", 266 to "sırayla diziliyor.")
                        fillRect(left, 340, 75, 60)
                        stroke = BasicStroke(3f)
                        drawOval(left, 440, 60, 60)
                        fillOval(left + 200, 440, 60, 60)
                        lines(590 to "Buna göre sıradaki şekil hangisidir?", 660 to "A) Kare      B) Daire")
                    }
                assertTrue("tilt=$tilt left=$left $box", box.y < 215 && box.y + box.height > 655)
            }
        }
    }
}
