package com.yanlisdefteri.app.paper

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.math.max

private const val TAG = "PaperLogo"
private const val MAX_SIDE = 1000

internal const val LOGO_PREFIX = "logo-"

/** Görseli küçültüp klasöre PNG olarak yazar; açılamayan ya da yazılamayan görselde null. */
internal fun copyLogo(
    resolver: ContentResolver,
    source: Uri,
    directory: File,
): File? {
    val target = File(directory, "$LOGO_PREFIX${UUID.randomUUID()}.png")
    var written = false
    try {
        val bitmap = decodeScaled(resolver, source) ?: return null
        directory.mkdirs()
        written = target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 0, it) }
    } catch (e: IOException) {
        Log.w(TAG, "Logo kopyalanamadı", e)
    } catch (e: SecurityException) {
        Log.w(TAG, "Logo için erişim izni yok", e)
    } finally {
        if (!written) target.delete()
    }
    return target.takeIf { written }
}

private fun decodeScaled(
    resolver: ContentResolver,
    source: Uri,
): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    val side = max(bounds.outWidth, bounds.outHeight)
    if (side <= 0) return null
    val factor = max(1, side / MAX_SIDE)
    val decoded =
        if (factor == 1) {
            resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it) }
        } else {
            resolver.openInputStream(source)?.use { decodeAveraged(it, factor) } ?: decodeSampled(resolver, source, factor)
        }
    return decoded?.upright(resolver.openInputStream(source)?.use { ExifInterface(it) })
}

// Bölge çözücünün açamadığı biçimler (ör. GIF) için.
private fun decodeSampled(
    resolver: ContentResolver,
    source: Uri,
    factor: Int,
): Bitmap? {
    val options = BitmapFactory.Options().apply { inSampleSize = Integer.highestOneBit(factor) }
    return resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, options) }
}

private fun Bitmap.upright(exif: ExifInterface?): Bitmap {
    val scale = minOf(1f, MAX_SIDE.toFloat() / max(width, height))
    val matrix = Matrix()
    matrix.postScale(scale, scale)
    if (exif?.isFlipped == true) matrix.postScale(-1f, 1f)
    matrix.postRotate((exif?.rotationDegrees ?: 0).toFloat())
    return if (matrix.isIdentity) this else Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
}
