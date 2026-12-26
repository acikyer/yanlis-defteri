package com.yanlisdefteri.imaging

import java.awt.BasicStroke
import java.awt.Color
import java.awt.Graphics2D
import java.awt.Rectangle

private val QUESTION_AREA = Rectangle(160, 150, 1180, 820)
private const val X = 200

private fun question(draw: Graphics2D.() -> Unit) = Question(QUESTION_AREA, draw)

private fun Graphics2D.say(
    lines: List<String>,
    top: Int,
    x: Int = X,
) {
    color = Color.BLACK
    textFont(30)
    lines.forEachIndexed { i, line -> drawString(line, x, top + i * 46) }
}

private val STEM = listOf("Aşağıdaki şekilde verilen bilgilere göre", "istenen değeri bulup işaretleyiniz.")
private const val ASK = "Buna göre aşağıdakilerden hangisi doğrudur?"

private fun Graphics2D.pen(
    width: Float,
    ink: Color = Color.BLACK,
) {
    color = ink
    stroke = BasicStroke(width)
}

/** Only thin lines and one letter labels, beside the text. */
val GEOMETRY =
    question {
        say(STEM, 200)
        pen(2f)
        drawPolygon(intArrayOf(300, 800, 480), intArrayOf(700, 700, 370), 3)
        drawLine(480, 370, 480, 700)
        say(listOf("A"), 360, 470)
        say(listOf("B"), 735, 270)
        say(listOf("C"), 735, 810)
        say(listOf("H"), 735, 470)
        say(listOf(ASK), 820)
        say(listOf("A) 3          B) 4          C) 5          D) 6"), 920)
    }

val COORDINATE_PLANE =
    question {
        say(STEM, 200)
        pen(3f)
        drawLine(300, 560, 800, 560)
        drawLine(550, 320, 550, 780)
        pen(2f, Color(110, 110, 110))
        for (i in -4..4) {
            drawLine(550 + i * 50, 360, 550 + i * 50, 760)
            drawLine(350, 560 + i * 50, 750, 560 + i * 50)
        }
        pen(3f, Color(30, 60, 200))
        drawLine(360, 740, 740, 380)
        say(listOf("x"), 570, 815)
        say(listOf("y"), 310, 540)
        say(listOf(ASK), 850)
        say(listOf("A) 1          B) 2          C) 3          D) 4"), 930)
    }

val TABLE =
    question {
        say(STEM, 200)
        pen(2f)
        for (row in 0..4) drawLine(230, 320 + row * 80, 1130, 320 + row * 80)
        for (column in 0..3) drawLine(230 + column * 300, 320, 230 + column * 300, 640)
        val cells = listOf("Ürün", "Adet", "Fiyat", "Kalem", "12", "3,5", "Defter", "7", "14", "Silgi", "4", "2,25")
        cells.forEachIndexed { i, cell -> say(listOf(cell), 372 + i / 3 * 80, 300 + i % 3 * 300) }
        say(listOf(ASK), 750)
        say(listOf("A) 140        B) 150        C) 160        D) 170"), 870)
    }

val COLOURED_GRAPH =
    question {
        say(STEM, 200)
        val inks = listOf(Color(200, 40, 40), Color(40, 140, 60), Color(30, 60, 200), Color(230, 180, 30))
        inks.forEachIndexed { i, ink ->
            color = ink
            fillRect(300 + i * 130, 640 - (i + 2) * 55, 80, (i + 2) * 55)
            say(listOf("${i + 1}. ay"), 690, 300 + i * 130)
        }
        pen(3f)
        drawLine(260, 640, 860, 640)
        drawLine(260, 290, 260, 640)
        say(listOf(ASK), 800)
        say(listOf("A) 1          B) 2          C) 3          D) 4"), 900)
    }

val TWO_COLUMN_CHOICES =
    question {
        say(STEM + ASK, 200)
        say(listOf("A) Yalnız birinci ifade", "B) Yalnız ikinci ifade"), 460)
        say(listOf("C) Birinci ve üçüncü", "D) İkinci ve üçüncü"), 460, 800)
    }

val SHAPE_CHOICES =
    question {
        say(STEM, 200)
        pen(3f, Color(30, 60, 200))
        drawOval(280, 400, 160, 160)
        pen(3f, Color(200, 40, 40))
        drawPolygon(intArrayOf(580, 760, 670), intArrayOf(560, 560, 400), 3)
        pen(3f, Color(40, 140, 60))
        drawRect(280, 650, 160, 140)
        pen(3f)
        drawPolygon(intArrayOf(580, 640, 720, 760, 670), intArrayOf(700, 790, 790, 700, 640), 5)
        listOf("A)", "B)", "C)", "D)").forEachIndexed { i, name ->
            say(listOf(name), 430 + i / 2 * 250, 215 + i % 2 * 300)
        }
        say(listOf(ASK), 890)
    }

val LONG_PARAGRAPH =
    question {
        say((SENTENCES + SENTENCES.reversed()).take(13), 210)
        say(listOf("A) 2,5        B) 140        C) 160        D) 170"), 900)
    }

val FRAMED =
    question {
        pen(3f)
        drawRect(175, 165, 1150, 790)
        say(STEM, 240)
        say(SENTENCES.take(4), 400)
        say(listOf("A) 8          B) 9          C) 10         D) 11"), 880)
    }

private fun boxed(fill: Color) =
    question {
        say(STEM, 200)
        color = fill
        fillRect(190, 320, 1000, 300)
        say(SENTENCES.take(4), 380)
        say(listOf(ASK), 750)
        say(listOf("A) 8          B) 9          C) 10         D) 11"), 870)
    }

val GRAY_BOX = boxed(Color(222, 222, 222))
val CREAM_BOX = boxed(Color(255, 250, 200))
val SKY_BOX = boxed(Color(225, 245, 255))

/** A figure far to the right of a narrow text column. */
val FIGURE_BESIDE_TEXT =
    question {
        say(listOf("Yandaki O merkezli çemberin", "yarıçapı aşağıdakilerden", "hangisine eşit olabilir?"), 260)
        pen(3f, Color(30, 60, 200))
        drawOval(900, 250, 330, 330)
        drawLine(1065, 415, 1230, 415)
        say(listOf("A) 3", "B) 4", "C) 5", "D) 6"), 560)
    }

val FIGURE_LEFT_OF_TEXT =
    question {
        pen(3f)
        drawPolygon(intArrayOf(220, 520, 220), intArrayOf(600, 600, 250), 3)
        say(listOf("Dik üçgenin alanı", "kaç santimetrekaredir?"), 260, 800)
        say(listOf("A) 3", "B) 4", "C) 5", "D) 6"), 450, 800)
    }

/** Upright lines that belong to the question: an axis, a table edge and a height. */
val UPRIGHT_LINES =
    question {
        say(STEM, 200)
        pen(3f)
        drawLine(215, 300, 215, 760)
        drawLine(700, 300, 700, 760)
        drawLine(215, 760, 700, 760)
        say(SENTENCES.take(1).map { it.take(24) }, 380, 240)
        say(listOf("12 cm", "9 cm"), 520, 730)
        say(listOf(ASK), 850)
        say(listOf("A) 8          B) 9          C) 10         D) 11"), 940)
    }

/** A dashed coloured symmetry line with the rest of the question under it. */
val SYMMETRY_LINE =
    question {
        say(STEM, 200)
        pen(3f)
        drawPolygon(intArrayOf(400, 600, 500), intArrayOf(460, 460, 320), 3)
        color = Color(200, 40, 40)
        stroke = BasicStroke(4f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, floatArrayOf(26f, 16f), 0f)
        drawLine(180, 520, 1320, 520)
        say(SENTENCES.take(4), 620)
        say(listOf("A) 8          B) 9          C) 10         D) 11"), 900)
    }

private fun headed(withHead: Boolean) =
    question {
        if (withHead) {
            color = Color(225, 110, 90)
            stroke = BasicStroke(3f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, floatArrayOf(26f, 14f), 0f)
            drawLine(560, 196, 1300, 196)
            say(listOf("3. Ünite"), 188, 1150)
        }
        say(STEM, 270)
        say(listOf(ASK), 520)
        say(listOf("A) 3          B) 4          C) 5          D) 6"), 620)
    }

/** The dashed rule under a page header, with the header's own small print just above it. */
val DASHED_HEAD = headed(true)

val BELOW_THE_HEAD = headed(false)
