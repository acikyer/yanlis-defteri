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
private val PNG_SIGNATURE = "\u0089PNG".toByteArray(Charsets.ISO_8859_1)
private val PNG_END = "IEND".toByteArray(Charsets.US_ASCII)
private val JPEG_END = "\u00FF\u00D9".toByteArray(Charsets.ISO_8859_1)

/** Kâğıda basılacak görsel okunamadı; [questionId] null ise logodur. */
class PaperImageException(
    val questionId: String?,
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
    questionId: String?,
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
    questionId: String?,
    checkpoint: Checkpoint = {},
): Raster {
    val size = imageSize(file, questionId)
    val limit = (printedWidthMm / MM_PER_INCH * PRINT_DPI).roundToInt().coerceAtLeast(1)
    return try {
        StripRows(file.path).use { rows ->
            if (size.width > limit * SHRINK_SLACK) {
                val height = (size.height.toFloat() * limit / size.width).roundToInt().coerceAtLeast(1)
                shrinkByArea(rows, size.width, size.height, limit, height, checkpoint)
            } else {
                copyRows(rows, size, checkpoint)
            }
        }
    } catch (error: IOException) {
        throw PaperImageException(questionId, file, error)
    }
}

private fun copyRows(
    source: RowSource,
    size: PixelSize,
    checkpoint: Checkpoint,
): Raster {
    val pixels = IntArray(size.width * size.height)
    val line = IntArray(size.width)
    for (row in 0 until size.height) {
        checkpoint.atRow(row)
        source.read(row, line)
        line.copyInto(pixels, row * size.width)
    }
    return Raster(size.width, size.height, pixels)
}

val androidJpeg =
    JpegCompressor { raster ->
        // Satır satır aktarılır; ikinci bir tam piksel dizisi açılmaz.
        val bitmap = Bitmap.createBitmap(raster.width, raster.height, Bitmap.Config.ARGB_8888)
        val bytes = ByteArrayOutputStream()
        try {
            val line = IntArray(raster.width)
            for (row in 0 until raster.height) {
                for (x in line.indices) line[x] = raster.pixels[row * raster.width + x] or (OPAQUE shl ALPHA_SHIFT)
                bitmap.setPixels(line, 0, raster.width, 0, row, raster.width, 1)
            }
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, bytes)) {
                throw IOException("JPEG sıkıştırılamadı")
            }
        } finally {
            bitmap.recycle()
        }
        bytes.toByteArray()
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
