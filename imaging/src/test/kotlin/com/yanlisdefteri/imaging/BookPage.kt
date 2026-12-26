package com.yanlisdefteri.imaging

import org.opencv.core.Mat
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Graphics2D
import java.awt.Rectangle

const val BOOK_WIDTH = 1600
const val BOOK_HEIGHT = 1300

/** One question of the synthetic textbook page: where a box would be drawn and what is printed there. */
class Question(
    val area: Rectangle,
    val draw: Graphics2D.() -> Unit,
)

private fun Graphics2D.lines(
    number: String,
    x: Int,
    top: Int,
    text: List<String>,
) {
    color = Color.BLACK
    textFont(24)
    drawString(number, x - 38, top)
    text.forEachIndexed { i, line -> drawString(line, x, top + i * 38) }
}

private fun Graphics2D.choices(
    x: Int,
    y: Int,
) {
    drawString("A) 2,5", x, y)
    drawString("B) 140", x + 180, y)
    drawString("C) 160", x + 360, y)
    drawString("D) 170", x + 540, y)
}

val FIRST_QUESTION =
    Question(Rectangle(75, 185, 690, 290)) {
        lines(
            "1.",
            120,
            215,
            listOf(
                "Bir kırtasiyede satılan ürünlerin fiyatları",
                "aşağıda verilmiştir. Kalem 3,5 liradır ve",
                "defterin fiyatı kalemin iki katından azdır.",
                "Ali'nin parası 12,25 lira olduğuna göre",
                "kaç tane kalem alabilir? İyi düşününüz.",
            ),
        )
        choices(120, 450)
    }

val SECOND_QUESTION =
    Question(Rectangle(75, 600, 700, 530)) {
        lines(
            "2.",
            120,
            630,
            listOf(
                "Aşağıdaki tabloda Işıl'ın aldığı ürünlerin",
                "miktarları kilogram olarak gösterilmiştir.",
            ),
        )
        stroke = BasicStroke(2f)
        for (row in 0..3) drawLine(105, 700 + row * 55, 775, 700 + row * 55)
        for (column in 0..2) drawLine(105 + column * 335, 700, 105 + column * 335, 865)
        listOf("Ürün" to "Miktar", "Şeker" to "3,5", "Süt" to "12,25").forEachIndexed { i, (name, amount) ->
            drawString(name, 230, 737 + i * 55)
            drawString(amount, 560, 737 + i * 55)
        }
        color = Color(200, 40, 120)
        fillOval(380, 885, 110, 110)
        color = Color.BLACK
        drawString("Şekil 1", 510, 950)
        lines("", 120, 1035, listOf("Buna göre toplam ağırlık kaç kilogramdır?"))
        choices(120, 1100)
    }

val RIGHT_QUESTION =
    Question(Rectangle(845, 185, 660, 290)) {
        lines(
            "3.",
            890,
            215,
            listOf(
                "Güneş sistemindeki gezegenlerin sayısı",
                "ile Dünya'nın uydularının sayısı toplanırsa",
                "hangi sonuç bulunur? Açıklayınız.",
                "Gece ve gündüz nasıl oluşur, yazınız.",
                "Mevsimler hangi harekete bağlıdır?",
            ),
        )
        textFont(24)
        drawString("A) 8        B) 9        C) 10        D) 11", 890, 450)
    }

/** Header band, two columns, dashed separator and border, side label and a dark binding edge. */
private fun Graphics2D.furniture() {
    color = Color(232, 120, 100)
    fillRect(40, 50, 1490, 80)
    color = Color.WHITE
    textFont(30)
    drawString("Doğrusal Denklemler", 620, 100)
    color = Color(190, 140, 110)
    stroke = BasicStroke(4f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, floatArrayOf(24f, 14f), 0f)
    drawLine(806, 160, 806, 1220)
    drawLine(50, 1200, 1520, 1200)
    drawLine(1525, 160, 1525, 1200)
    color = Color(40, 40, 40)
    fillRect(0, 0, 18, BOOK_HEIGHT)
    val upright = transform
    rotate(Math.PI / 2, 1565.0, 500.0)
    color = Color(40, 50, 150)
    textFont(26)
    drawString("HiperZeka", 1500, 510)
    transform = upright
}

fun bookPage(): Mat =
    canvas(BOOK_WIDTH, BOOK_HEIGHT) {
        furniture()
        listOf(FIRST_QUESTION, SECOND_QUESTION, RIGHT_QUESTION).forEach { it.draw(this) }
    }

/** The question alone on clean paper: the reference for what the output must contain. */
fun alone(question: Question): Mat = canvas(BOOK_WIDTH, BOOK_HEIGHT) { question.draw(this) }
