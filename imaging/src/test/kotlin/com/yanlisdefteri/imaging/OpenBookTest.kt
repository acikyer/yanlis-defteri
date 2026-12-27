package com.yanlisdefteri.imaging

import com.yanlisdefteri.imaging.block.questionBlock
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.awt.Color
import java.awt.GradientPaint
import java.awt.Graphics2D
import kotlin.math.abs

private val QUESTION =
    listOf(
        "Bir sayının üç katının beş eksiği on altıdır. Aynı",
        "sayının iki katı ile dört fazlası toplanıyor. Elde",
        "edilen toplam bir başka sayının yarısına eşittir.",
        "Buna göre bu iki sayının toplamı kaçtır? Bulunuz.",
        "A) 12          B) 18          C) 24          D) 30",
    )

private fun boxOn(
    hint: Rect,
    blur: Double = 0.0,
    draw: Graphics2D.() -> Unit,
): Rect {
    val page =
        canvas {
            color = Color.BLACK
            textFont(30)
            draw()
        }
    if (blur > 0) Imgproc.GaussianBlur(page, page, Size(0.0, 0.0), blur)
    val right = (hint.x + hint.width).toDouble()
    val bottom = (hint.y + hint.height).toDouble()
    val left = hint.x.toDouble()
    val top = hint.y.toDouble()
    val found = questionBlock(page, listOf(Point(left, top), Point(right, top), Point(right, bottom), Point(left, bottom)))
    page.release()
    return checkNotNull(found).box
}

private fun Graphics2D.lines(
    x: Int,
    y: Int,
    texts: List<String>,
) = texts.forEachIndexed { i, text -> drawString(text, x, y + 50 * i) }

/** A dark upright valley, soft on both sides and lighter further down, such as the one between two pages. */
private fun Graphics2D.fold(x: Int) {
    for (y in 0 until 900) {
        val dark = Color(20 + y / 15, 20 + y / 15, 20 + y / 15)
        paint = GradientPaint(x - 50f, 0f, Color.WHITE, x.toFloat(), 0f, dark)
        fillRect(x - 50, y, 50, 1)
        paint = GradientPaint(x.toFloat(), 0f, dark, x + 50f, 0f, Color.WHITE)
        fillRect(x, y, 50, 1)
    }
    color = Color.BLACK
}

class OpenBookTest {
    @Before
    fun load() {
        checkNotNull(Engines.engine)
    }

    @Test
    fun theFoldKeepsTheOtherPageOut() {
        val box =
            boxOn(Rect(60, 250, 1120, 330)) {
                fold(260)
                lines(70, 285, listOf("uzunluğu", "altıgen", "elde", "ediliyor", "bulunuz"))
                lines(360, 300, QUESTION)
            }
        assertTrue("$box", box.x in 262..360 && box.x + box.width > 1050 && box.y + box.height > 498)
    }

    @Test
    fun theEdgeOfTheDeskIsNoPictureOfTheQuestion() {
        val box =
            boxOn(Rect(40, 250, 1120, 510)) {
                lines(170, 100, listOf("Yukarıdaki sayılardan asal olanların toplamı", "kaç tanedir, bulup yazınız?"))
                fillPolygon(intArrayOf(8, 30, 40, 700, 700, 8), intArrayOf(300, 300, 850, 870, 899, 899), 6)
                lines(170, 350, QUESTION)
            }
        assertTrue("$box", box.y > 290 && box.y + box.height in 548..600)
    }

    @Test
    fun aPictureAtTheSideDoesNotBringInTheQuestionAbove() {
        val box =
            boxOn(Rect(100, 270, 1080, 420)) {
                lines(170, 90, listOf("Yukarıdaki sayılardan asal olanların toplamı", "kaç tanedir, bulup yazınız?"))
                fillRect(1120, 110, 55, 270)
                lines(170, 440, QUESTION)
                fillOval(300, 290, 110, 110)
                fillOval(700, 290, 110, 110)
            }
        assertTrue("$box", box.y in 200..292 && box.y + box.height > 638)
    }

    @Test
    fun aTallDarkPictureBesideTheTextStays() {
        for ((width, height) in listOf(300 to 260, 120 to 260, 24 to 300)) {
            val box =
                boxOn(Rect(100, 250, 1080, 330)) {
                    lines(130, 300, QUESTION.map { it.take(34) })
                    fillRect(800, 270, width, height)
                }
            assertTrue("$width $box", box.x <= 130 && box.x + box.width >= 800 + width && box.y + box.height >= 270 + height)
        }
    }

    @Test
    fun aPrintedUprightRuleDoesNotCutTheQuestion() {
        for (width in listOf(3, 6, 24)) {
            val table =
                boxOn(Rect(90, 200, 1010, 320)) {
                    for (row in 0..4) {
                        listOf("Kalem", "Defter", "Çanta").forEachIndexed { i, text ->
                            drawString(
                                text,
                                130 + 340 * i,
                                240 + 55 * row,
                            )
                        }
                    }
                    fillRect(450, 205, width, 280)
                    fillRect(790, 205, width, 280)
                }
            assertTrue("$width $table", table.x <= 130 && table.x + table.width > 860)
            val choices =
                boxOn(Rect(90, 200, 1010, 320)) {
                    lines(100, 240, QUESTION.map { it.take(30) })
                    fillRect(660, 205, width, 290)
                    lines(720, 240, listOf("A) 12", "B) 18", "C) 24", "D) 30"))
                }
            assertTrue("$width $choices", choices.x <= 100 && choices.x + choices.width > 780)
        }
    }

    @Test
    fun aRuleWithATintedStripIsNoFold() {
        for (tint in listOf(190, 210)) {
            val box =
                boxOn(Rect(90, 200, 1010, 520)) {
                    lines(100, 330, QUESTION.take(3).map { it.take(24) })
                    color = Color(tint, tint, tint)
                    fillRect(690, 215, 30, 490)
                    color = Color(60, 60, 60)
                    fillRect(700, 220, 10, 480)
                    color = Color.BLACK
                    for (i in 0..4) drawString("${40 - 10 * i} derece", 800, 250 + 105 * i)
                }
            assertTrue("$tint $box", box.x <= 100 && box.x + box.width > 900 && box.y + box.height > 660)
        }
    }

    @Test
    fun aRuleInThreeTonesIsNoFold() {
        for (width in listOf(4, 8)) {
            val box =
                boxOn(Rect(90, 200, 1010, 520)) {
                    lines(100, 330, QUESTION.take(3).map { it.take(24) })
                    listOf(60, 140, 200).forEachIndexed { i, tone ->
                        color = Color(tone, tone, tone)
                        fillRect(700 + width * i, 215, width, 490)
                    }
                    color = Color.BLACK
                    for (i in 0..4) drawString("${40 - 10 * i} derece", 800, 250 + 105 * i)
                }
            assertTrue("$width $box", box.x <= 100 && box.x + box.width > 900 && box.y + box.height > 660)
        }
    }

    @Test
    fun aRoundedBarOverATintedPanelIsNoFold() {
        val box =
            boxOn(Rect(90, 200, 1010, 520), blur = 1.0) {
                lines(100, 330, QUESTION.take(3).map { it.take(24) })
                color = Color(190, 190, 190)
                fillRect(610, 550, 210, 150)
                for (i in 0 until 30) {
                    val tone = 100 + 8 * abs(i - 15)
                    color = Color(tone, tone, tone)
                    fillRect(700 + i, 220, 1, 480)
                }
                color = Color.BLACK
                for (i in 0..4) drawString("${40 - 10 * i} derece", 850, 250 + 105 * i)
            }
        assertTrue("$box", box.x <= 100 && box.x + box.width > 950 && box.y + box.height > 660)
    }

    @Test
    fun aBoxOfPrintCloseBesideTheTextStays() {
        for (short in listOf(0, 50, 70)) {
            val box =
                boxOn(Rect(90, 250, 810 - short, 390)) {
                    QUESTION.forEachIndexed { i, text ->
                        val line = text.take(24)
                        drawString(line, 508 - fontMetrics.stringWidth(line), 290 + 46 * i)
                        drawString("Ali 1$i", 532, 290 + 46 * i)
                    }
                    drawRect(520, 255, 380, 240)
                    fillOval(700, 300, 120, 120)
                    drawString("A) 12     B) 18     C) 24", 100, 600)
                }
            assertTrue("$short $box", box.x + box.width > 818 && box.y + box.height > 596)
        }
    }

    @Test
    fun choicesTheRoughBoxMissesUnderAPictureStay() {
        for (missed in listOf(40, 80)) {
            val box =
                boxOn(Rect(90, 90, 1080, 730 - missed)) {
                    lines(130, 130, QUESTION.dropLast(1))
                    fillRect(300, 320, 500, 400)
                    drawString(QUESTION.last(), 130, 808)
                }
            assertTrue("$missed $box", box.y + box.height > 804)
        }
    }
}
