package com.yanlisdefteri.app.processing.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import androidx.core.graphics.createBitmap
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.IOException

private const val MAX_PIXELS = 20_000_000L
private const val QUARTER = 90f
private const val HALF = 180f

/** EXIF dönüşü ve aynası uygulanmış, saydamlığı beyaza basılmış fotoğraf; [bitmap] çağıranındır. */
internal class DecodedPhoto(
    val bitmap: Bitmap,
    val focal35mm: Double?,
)

internal fun sampleSizeFor(
    width: Int,
    height: Int,
): Int {
    var sample = 1
    while ((width.toLong() / sample) * (height.toLong() / sample) > MAX_PIXELS) sample *= 2
    return sample
}

internal fun decodePhoto(file: File): DecodedPhoto {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Fotoğraf açılamadı")
    val options =
        BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
    val decoded = BitmapFactory.decodeFile(file.path, options) ?: throw IOException("Fotoğraf açılamadı")
    val exif = ExifInterface(file)
    val focal = exif.getAttributeInt(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, 0)
    return DecodedPhoto(opaque(oriented(decoded, exif)), focal.takeIf { it > 0 }?.toDouble())
}

private fun oriented(
    source: Bitmap,
    exif: ExifInterface,
): Bitmap {
    val matrix = Matrix()
    when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(HALF)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> matrix.apply { setRotate(QUARTER) }.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(QUARTER)
        ExifInterface.ORIENTATION_TRANSVERSE -> matrix.apply { setRotate(-QUARTER) }.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-QUARTER)
        else -> return source
    }
    val turned = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    if (turned !== source) source.recycle()
    return turned
}

// BGR'a çevirirken alfa atılır; saydam zemin siyah kalmasın.
private fun opaque(source: Bitmap): Bitmap {
    if (!source.hasAlpha()) return source
    val flat = createBitmap(source.width, source.height)
    Canvas(flat).apply {
        drawColor(Color.WHITE)
        drawBitmap(source, 0f, 0f, null)
    }
    source.recycle()
    return flat
}
