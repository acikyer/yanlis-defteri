package com.yanlisdefteri.imaging

import org.opencv.core.Mat
import java.awt.BasicStroke
import java.awt.Graphics2D

private const val ASK = "Buna göre aşağıdakilerden hangisi doğrudur?"

private fun Graphics2D.lines(
    lines: List<String>,
    top: Int,
    x: Int = 200,
) {
    textFont(30)
    lines.forEachIndexed { i, line -> drawString(line, x, top + i * 46) }
}

/** [neighbours] adds what a looser crop takes in: the end of the question above and the start of the one below. */
private fun textQuestion(
    stem: List<String>,
    choices: String,
    neighbours: Boolean = false,
): Mat =
    canvas {
        if (neighbours) {
            lines(listOf("A) 4          B) 9          C) 11         D) 17"), 90)
            lines(listOf("Aşağıdaki soruyu yandaki bilgilere göre çözünüz."), 760)
        }
        lines(stem, 220)
        lines(listOf(ASK), 520)
        lines(listOf(choices), 620)
    }

/** Two different text only questions set the same way: one typeface, one layout, the same closing line. */
fun marketQuestion(neighbours: Boolean = false): Mat =
    textQuestion(
        listOf(
            "Bir manav sabah tezgâhına 48 kilogram elma ve 36 kilogram",
            "armut koymuştur. Elmaların dörtte biri, armutların üçte biri",
            "öğleye kadar satılmıştır. Kalan meyveler eşit ağırlıkta",
            "kasalara hiç artmayacak biçimde yerleştirilecektir.",
        ),
        "A) 12          B) 15          C) 18          D) 21",
        neighbours,
    )

fun gardenQuestion(): Mat =
    textQuestion(
        listOf(
            "Dikdörtgen şeklindeki bir bahçenin çevresine köşelere de",
            "gelmek şartıyla eşit aralıklarla fidan dikilecektir. Uzun",
            "kenarı 90 metre olan bahçe için toplam 25 fidan yeterli",
            "gelmiş, her fidana haftada 7 litre su verilmiştir.",
        ),
        "A) 30          B) 45          C) 60          D) 75",
    )

private fun tableQuestion(
    stem: List<String>,
    cells: List<String>,
    choices: String,
): Mat =
    canvas {
        lines(stem, 200)
        stroke = BasicStroke(2f)
        for (row in 0..4) drawLine(230, 320 + row * 80, 1130, 320 + row * 80)
        for (column in 0..3) drawLine(230 + column * 300, 320, 230 + column * 300, 640)
        cells.forEachIndexed { i, cell -> lines(listOf(cell), 372 + i / 3 * 80, 300 + i % 3 * 300) }
        lines(listOf(ASK), 750)
        lines(listOf(choices), 870)
    }

/** The same table skeleton with other content. */
fun stationeryTable(): Mat =
    tableQuestion(
        listOf("Bir kırtasiyedeki ürünlerin satış bilgileri", "aşağıdaki tabloda gösterilmiştir."),
        listOf("Ürün", "Adet", "Fiyat", "Kalem", "12", "3,5", "Defter", "7", "14", "Silgi", "4", "2,25"),
        "A) 140        B) 150        C) 160        D) 170",
    )

fun cityTable(): Mat =
    tableQuestion(
        listOf("Üç şehirde ölçülen hava sıcaklıkları ve yağış", "miktarları çizelgede verilmiştir."),
        listOf("Şehir", "Sıcaklık", "Yağış", "Rize", "18", "230", "Konya", "26", "41", "Muğla", "31", "9"),
        "A) 25         B) 38         C) 57         D) 92",
    )

private fun figureQuestion(
    stem: List<String>,
    choices: String,
    figure: Graphics2D.() -> Unit,
): Mat =
    canvas {
        lines(stem, 200)
        stroke = BasicStroke(3f)
        figure()
        lines(listOf(ASK), 820)
        lines(listOf(choices), 920)
    }

fun triangleQuestion(): Mat =
    figureQuestion(
        listOf("Yandaki ABC üçgeninde AH yüksekliği çizilmiştir.", "Verilen uzunluklar santimetre cinsindendir."),
        "A) 3          B) 4          C) 5          D) 6",
    ) {
        drawPolygon(intArrayOf(300, 800, 480), intArrayOf(700, 700, 370), 3)
        drawLine(480, 370, 480, 700)
        lines(listOf("A"), 360, 470)
        lines(listOf("B"), 735, 270)
        lines(listOf("C"), 735, 810)
    }

fun circleQuestion(): Mat =
    figureQuestion(
        listOf("O merkezli çemberin içine bir kare yerleştirilmiş,", "köşeleri çember üzerinde işaretlenmiştir."),
        "A) 18         B) 24         C) 32         D) 36",
    ) {
        drawOval(420, 320, 400, 400)
        drawPolygon(intArrayOf(620, 820, 620, 420), intArrayOf(320, 520, 720, 520), 4)
        drawLine(620, 520, 820, 520)
        lines(listOf("O"), 505, 590)
    }
