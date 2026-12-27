package com.yanlisdefteri.app.ui.tagging

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

internal const val SOLUTION_MAX_EDGE = 3000
private const val JPEG_QUALITY = 90

class BrokenImageException : IOException("Görsel çözülemedi.")

/** Çekilen dosya artık yok; yeniden denemek işe yaramaz. */
class MissingPhotoException : FileNotFoundException("Fotoğraf bulunamadı.")

/** En uzun kenarı sınıra indirir ve EXIF yönünü uygular. */
internal fun readSolutionImage(
    source: SolutionSource,
    resolver: ContentResolver,
): Bitmap {
    fun open(): InputStream =
        when (source) {
            is SolutionSource.CameraFile -> File(source.path).inputStream()
            is SolutionSource.Gallery -> resolver.openInputStream(source.uri) ?: throw FileNotFoundException()
        }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    open().use { BitmapFactory.decodeStream(it, null, bounds) }
    val longest = maxOf(bounds.outWidth, bounds.outHeight)
    if (longest <= 0) throw BrokenImageException()
    val options = scaledOptions(longest)
    val decoded = open().use { BitmapFactory.decodeStream(it, null, options) } ?: throw BrokenImageException()
    val exif = open().use { ExifInterface(it) }
    return decoded.upright(exif.rotationDegrees, exif.isFlipped)
}

private fun scaledOptions(longest: Int): BitmapFactory.Options {
    var sample = 1
    while (longest / (sample * 2) >= SOLUTION_MAX_EDGE) sample *= 2
    return BitmapFactory.Options().apply {
        inSampleSize = sample
        val sampled = (longest + sample - 1) / sample
        if (sampled > SOLUTION_MAX_EDGE) {
            inDensity = sampled
            inTargetDensity = SOLUTION_MAX_EDGE
        }
    }
}

// EXIF sırası: önce yatay ayna, sonra saat yönünde döndürme.
private fun Bitmap.upright(
    degrees: Int,
    flipped: Boolean,
): Bitmap {
    if (degrees == 0 && !flipped) return this
    val matrix =
        Matrix().apply {
            if (flipped) postScale(-1f, 1f)
            postRotate(degrees.toFloat())
        }
    return Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
}

internal fun writeJpeg(
    bitmap: Bitmap,
    out: OutputStream,
) {
    // JPEG saydamlık tutmaz; saydam yerler siyah değil beyaz olsun.
    val opaque = if (bitmap.hasAlpha()) bitmap.onWhite() else bitmap
    if (!opaque.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) throw IOException("Görsel yazılamadı.")
}

private fun Bitmap.onWhite(): Bitmap {
    val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    Canvas(result).apply {
        drawColor(Color.WHITE)
        drawBitmap(this@onWhite, Matrix(), null)
    }
    return result
}
