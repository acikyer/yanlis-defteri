package com.yanlisdefteri.imaging

import org.opencv.core.CvType
import org.opencv.core.Mat
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.awt.image.DataBufferByte

const val PAGE_WIDTH = 1500
const val PAGE_HEIGHT = 1100
const val LEFT = 90

/** Test engine shared by all tests; the native library comes from the desktop OpenCV package. */
object Engines {
    val engine: OpenCvImagingEngine by lazy { OpenCvImagingEngine { nu.pattern.OpenCV.loadLocally() } }
}

val SENTENCES =
    listOf(
        "Bir kırtasiyede satılan ürünlerin fiyatları aşağıda verilmiştir.",
        "Öğrenciler 3,5 kilogram şeker ile 12,25 litre süt almıştır.",
        "Ali'nin kumbarasında bulunan paraların toplamı kaç liradır?",
        "Işıl çiğ köfte için ğ, ş, ç, ö, ü ve İ harflerini yazdı.",
        "Buna göre aşağıdaki ifadelerden hangisi her zaman doğrudur?",
        "Dikdörtgenin kısa kenarı 24 santimetre, uzun kenarı 36 santimetredir.",
        "Kutudan rastgele seçilen bir topun mavi olma olasılığı nedir?",
    )

val OTHER_SENTENCES =
    listOf(
        "Güneş sistemi.",
        "Dünya kendi ekseni etrafında dönerken gece ve gündüz oluşur, mevsimler ise yıllık harekete bağlıdır.",
        "Hücre zarı seçici geçirgendir.",
        "Fotosentez sırasında bitkiler karbondioksit kullanır ve oksijen üretir; bu olay ışıkta gerçekleşir.",
    )

fun matOf(image: BufferedImage): Mat {
    val mat = Mat(image.height, image.width, CvType.CV_8UC3)
    mat.put(0, 0, (image.raster.dataBuffer as DataBufferByte).data)
    return mat
}

fun canvas(
    width: Int = PAGE_WIDTH,
    height: Int = PAGE_HEIGHT,
    paper: Color = Color.WHITE,
    draw: Graphics2D.() -> Unit,
): Mat {
    System.setProperty("java.awt.headless", "true")
    val image = BufferedImage(width, height, BufferedImage.TYPE_3BYTE_BGR)
    val graphics = image.createGraphics()
    graphics.color = paper
    graphics.fillRect(0, 0, width, height)
    graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
    graphics.color = Color.BLACK
    graphics.draw()
    graphics.dispose()
    return matOf(image)
}

/** The typefaces the pages are printed in; shipped with the tests so that every machine draws the same page. */
enum class Face(
    private val file: String,
) {
    SANS("DejaVuSans.ttf"),
    SERIF("DejaVuSerif.ttf"),
    ;

    val font: Font by lazy {
        requireNotNull(Face::class.java.getResourceAsStream("/fonts/$file")) { "Missing test font $file" }
            .use { Font.createFont(Font.TRUETYPE_FONT, it) }
    }

    companion object {
        var current = SANS
    }
}

fun Graphics2D.textFont(size: Int = 34) {
    font = Face.current.font.deriveFont(size.toFloat())
}

fun Graphics2D.paragraph(
    sentences: List<String>,
    top: Int,
    spacing: Int = 62,
) {
    textFont()
    sentences.forEachIndexed { i, sentence -> drawString(sentence, LEFT, top + i * spacing) }
}

/** A fraction with a bar and a power, the small marks that must survive. */
fun Graphics2D.mathLine(y: Int) {
    textFont()
    drawString("A)  x", LEFT, y)
    textFont(20)
    drawString("2", LEFT + 92, y - 18)
    textFont()
    drawString("+ 1,5 =", LEFT + 115, y)
    drawString("3", LEFT + 270, y - 26)
    fillRect(LEFT + 262, y - 16, 36, 3)
    drawString("4", LEFT + 270, y + 20)
    drawString("B) 2,75        C) 160        D) 170", LEFT + 420, y)
}

/** Text only page, the reference for counting letters. */
fun textPage(): Mat =
    canvas {
        paragraph(SENTENCES, 110)
        paragraph(SENTENCES.reversed(), 590)
        mathLine(1040)
    }

/** A page with a table and a filled coloured shape between the lines. */
fun figurePage(): Mat =
    canvas {
        paragraph(SENTENCES.take(4), 110)
        color = Color(200, 40, 120)
        fillOval(LEFT + 100, 380, 220, 220)
        color = Color(240, 190, 20)
        fillRect(LEFT + 450, 380, 260, 200)
        color = Color.BLACK
        stroke = BasicStroke(2f)
        for (row in 0..3) drawLine(900, 390 + row * 60, 1300, 390 + row * 60)
        for (column in 0..2) drawLine(900 + column * 200, 390, 900 + column * 200, 570)
        textFont(30)
        drawString("Kalem", 950, 432)
        drawString("2x + 10", 1150, 432)
        paragraph(SENTENCES.drop(3), 700)
        mathLine(1010)
    }

/** A freehand line in ballpoint colours: uneven path, width changing with the pressure of the hand. */
fun Graphics2D.scribble(
    ink: Color,
    x: Int,
    y: Int,
    length: Int,
) {
    color = ink
    var previousX = x
    var previousY = y
    for (step in 1..length / 20) {
        val nextX = x + step * 20
        val nextY = y + (Math.sin(step * 0.7) * 17 + Math.sin(step * 1.9) * 9).toInt() + step * 2
        val width = 4.5f + 2.5f * Math.sin(step * 0.45).toFloat()
        stroke = BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        drawLine(previousX, previousY, nextX, nextY)
        previousX = nextX
        previousY = nextY
    }
    color = Color.BLACK
}
