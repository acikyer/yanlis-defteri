package com.yanlisdefteri.app.paper.pdf

import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream

private const val POINTS_PER_INCH = 72f
private const val MM_PER_INCH = 25.4f
private const val BYTE_MASK = 0xFF

fun mmToPt(mm: Float): Float = mm * POINTS_PER_INCH / MM_PER_INCH

fun ptToMm(pt: Float): Float = pt * MM_PER_INCH / POINTS_PER_INCH

/** Yerel ayardan bağımsız PDF sayısı (ondalık ayırıcı her zaman nokta). */
fun pdfNumber(value: Float): String = String.format(Locale.ROOT, "%.3f", value).trimEnd('0').trimEnd('.')

fun pdfHex(bytes: ByteArray): String =
    bytes.joinToString(separator = "", prefix = "<", postfix = ">") { byte ->
        (byte.toInt() and BYTE_MASK).toString(radix = 16).padStart(2, '0').uppercase(Locale.ROOT)
    }

fun pdfTextString(text: String): String = pdfHex("\uFEFF$text".toByteArray(Charsets.UTF_16BE))

fun deflate(data: ByteArray): ByteArray {
    val deflater = Deflater(Deflater.BEST_COMPRESSION)
    val bytes = ByteArrayOutputStream()
    try {
        DeflaterOutputStream(bytes, deflater).use { it.write(data) }
    } finally {
        deflater.end()
    }
    return bytes.toByteArray()
}
