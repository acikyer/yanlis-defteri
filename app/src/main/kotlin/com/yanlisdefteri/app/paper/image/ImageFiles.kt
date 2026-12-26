package com.yanlisdefteri.app.paper.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import kotlin.math.roundToInt

private const val PRINT_DPI = 400f
private const val MM_PER_INCH = 25.4f

// Bu orandan az fazlalık için yeniden örnekleme yapılmaz; keskinlik korunur.
private const val SHRINK_SLACK = 1.05f
private const val JPEG_QUALITY = 90
private const val OPAQUE = 255
private const val TAIL_BYTES = 65_536L
private const val ALPHA_SHIFT = 24
private const val COLOR_MASK = 0xFFFFFF
private val PNG_SIGNATURE = "\u0089PNG".toByteArray(Charsets.ISO_8859_1)
private val PNG_END = "IEND".toByteArray(Charsets.US_ASCII)
private val JPEG_END = "\u00FF\u00D9".toByteArray(Charsets.ISO_8859_1)

/** Kâğıda basılacak görsel okunamadı; [questionId] null ise logodur. */
class PaperImageException(
    val questionId: Long?,
    file: File,
    cause: Throwable? = null,
) : IOException("Görsel okunamadı: ${file.name}", cause)

data class PixelSize(
    val width: Int,
    val height: Int,
)

/** Dosyayı açmadan boyutunu okur; eksik, bozuk ya da yarım dosyada hata verir. */
fun imageSize(
    file: File,
    questionId: Long?,
): PixelSize {
    val complete =
        try {
            isComplete(file)
        } catch (error: IOException) {
            throw PaperImageException(questionId, file, error)
        }
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    if (complete) BitmapFactory.decodeFile(file.path, options)
    if (options.outWidth <= 0 || options.outHeight <= 0) throw PaperImageException(questionId, file)
    return PixelSize(options.outWidth, options.outHeight)
}

/** Basılı genişlikte yaklaşık 400 dpi'yi aşmayacak biçimde açar; asla büyütmez. */
fun loadForPrint(
    file: File,
    printedWidthMm: Float,
    questionId: Long?,
): Raster {
    val size = imageSize(file, questionId)
    val limit = (printedWidthMm / MM_PER_INCH * PRINT_DPI).roundToInt().coerceAtLeast(1)
    val shrink = size.width > limit * SHRINK_SLACK
    var sample = 1
    while (shrink && size.width / (sample * 2) >= limit) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    val bitmap = BitmapFactory.decodeFile(file.path, options) ?: throw PaperImageException(questionId, file)
    try {
        val source =
            RowSource { row, target ->
                bitmap.getPixels(target, 0, bitmap.width, 0, row, bitmap.width, 1)
                for (index in target.indices) target[index] = onWhite(target[index])
            }
        if (shrink && bitmap.width > limit) {
            val height = (size.height.toFloat() * limit / size.width).roundToInt().coerceAtLeast(1)
            return shrinkByArea(source, bitmap.width, bitmap.height, limit, height)
        }
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        for (index in pixels.indices) pixels[index] = onWhite(pixels[index])
        return Raster(bitmap.width, bitmap.height, pixels)
    } finally {
        bitmap.recycle()
    }
}

val androidJpeg =
    JpegCompressor { raster ->
        val opaque = IntArray(raster.pixels.size) { raster.pixels[it] or (OPAQUE shl ALPHA_SHIFT) }
        val bitmap = Bitmap.createBitmap(opaque, raster.width, raster.height, Bitmap.Config.ARGB_8888)
        val bytes = ByteArrayOutputStream()
        try {
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, bytes)) {
                throw IOException("JPEG sıkıştırılamadı")
            }
        } finally {
            bitmap.recycle()
        }
        bytes.toByteArray()
    }

private fun onWhite(argb: Int): Int {
    val alpha = argb ushr ALPHA_SHIFT
    if (alpha == OPAQUE) return argb and COLOR_MASK
    val blend = { part: Int -> (part * alpha + OPAQUE * (OPAQUE - alpha)) / OPAQUE }
    return rgb(blend(red(argb)), blend(green(argb)), blend(blue(argb)))
}

// Android yarım dosyayı hata vermeden kısmen açar; bitiş işareti bu yüzden ayrıca aranır.
private fun isComplete(file: File): Boolean =
    RandomAccessFile(file, "r").use { input ->
        val head = ByteArray(PNG_SIGNATURE.size)
        input.readFully(head)
        val tail = ByteArray(minOf(input.length(), TAIL_BYTES).toInt())
        input.seek(input.length() - tail.size)
        input.readFully(tail)
        val marker = if (head.contentEquals(PNG_SIGNATURE)) PNG_END else JPEG_END
        (tail.size - marker.size downTo 0).any { start -> marker.indices.all { tail[start + it] == marker[it] } }
    }
