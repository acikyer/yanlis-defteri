// PDF kutusu dört sayıdır.
@file:Suppress("DestructuringDeclarationWithTooManyEntries")

package com.yanlisdefteri.app.e2e.paper

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.yanlisdefteri.app.paper.PdfReading
import com.yanlisdefteri.core.qr.QrPayload
import com.yanlisdefteri.core.qr.QrScan
import java.io.File
import kotlin.math.roundToInt

private const val PIXELS_PER_POINT = 8
private const val QUIET_POINTS = 6f

/** Sayfaya basılan dikdörtgen; koordinatlar punto, sol alttan. */
data class PdfBox(
    val left: Float,
    val bottom: Float,
    val width: Float,
    val height: Float,
) {
    val right get() = left + width
    val top get() = bottom + height
}

/** Üretilen dosyanın kendisinden okunan sayfa. */
class PrintedPage(
    val texts: List<String>,
    val images: List<PdfBox>,
    /** Sayfa sırasında, vektör çizimden yeniden boyanıp çözülen karekod içerikleri. */
    val codes: List<String>,
    /** Yatay ve dikey çizgiler; kesikli olanlar ayrı. */
    val solidLines: List<PdfBox>,
    val dashedLines: List<PdfBox>,
)

class PrintedPdf(
    val file: File,
) {
    private val reading = PdfReading(file)

    val sizes: List<Pair<Int, Int>> =
        reading.dictionaries("/Type /Page ").map { page ->
            val box = checkNotNull(Regex("/MediaBox \\[0 0 (\\S+) (\\S+)]").find(page)) { "MediaBox yok" }
            box.groupValues[1].toFloat().roundToInt() to box.groupValues[2].toFloat().roundToInt()
        }

    val pages: List<PrintedPage> = reading.dictionaries("/Type /Page ").zip(reading.pageTexts(), ::page)

    val texts get() = pages.flatMap { it.texts }

    val images get() = pages.flatMap { it.images }

    /** Karekodların gösterdiği soru kimlikleri, baskı sırasıyla. */
    val questionIds: List<String>
        get() = pages.flatMap { it.codes }.map { (QrPayload.decode(it) as QrScan.Question).questionId }

    val numbers get() = texts.filter { Regex("\\d+\\.").matches(it) }

    private fun page(
        dictionary: String,
        texts: List<String>,
    ): PrintedPage {
        val content = String(reading.inflated(reading.reference(dictionary, "/Contents")), Charsets.US_ASCII)
        val images =
            Regex("q (\\S+) 0 0 (\\S+) (\\S+) (\\S+) cm /Im\\d+ Do Q").findAll(content).map {
                val (width, height, left, bottom) = it.destructured
                PdfBox(left.toFloat(), bottom.toFloat(), width.toFloat(), height.toFloat())
            }
        val codes =
            Regex("q 0 g\n((?:[^\n]+ re\n)+)f Q").findAll(content).map { decode(boxes(it.groupValues[1])) }
        val lines = Regex("q \\S+ w \\S+ G (\\[\\S+] 0 d )?(\\S+) (\\S+) m (\\S+) (\\S+) l S Q").findAll(content)
        val (dashed, solid) = lines.toList().partition { it.groupValues[1].isNotEmpty() }
        return PrintedPage(texts, images.toList(), codes.toList(), solid.map(::line), dashed.map(::line))
    }

    private fun line(match: MatchResult): PdfBox {
        val (x1, y1, x2, y2) = match.groupValues.drop(2).map { it.toFloat() }
        return PdfBox(minOf(x1, x2), minOf(y1, y2), maxOf(x1, x2) - minOf(x1, x2), maxOf(y1, y2) - minOf(y1, y2))
    }

    private fun boxes(path: String): List<PdfBox> =
        path.trim().lines().map { line ->
            val (left, bottom, width, height) = line.split(' ').take(4).map { it.toFloat() }
            PdfBox(left, bottom, width, height)
        }

    private fun decode(code: List<PdfBox>): String {
        val left = code.minOf { it.left } - QUIET_POINTS
        val top = code.maxOf { it.top } + QUIET_POINTS
        val width = ((code.maxOf { it.right } + QUIET_POINTS - left) * PIXELS_PER_POINT).roundToInt()
        val height = ((top - code.minOf { it.bottom } + QUIET_POINTS) * PIXELS_PER_POINT).roundToInt()
        val pixels = IntArray(width * height) { -1 }
        code.forEach { box ->
            val columns = scaled(box.left - left) until scaled(box.right - left)
            for (y in scaled(top - box.top) until scaled(top - box.bottom)) {
                for (x in columns) pixels[y * width + x] = 0xFF shl 24
            }
        }
        val bitmap = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(width, height, pixels)))
        return QRCodeReader().decode(bitmap, mapOf(DecodeHintType.PURE_BARCODE to true)).text
    }

    private fun scaled(points: Float) = (points * PIXELS_PER_POINT).roundToInt()
}
