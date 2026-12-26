package com.yanlisdefteri.app.ui.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

private const val TAG = "PhotoLoader"
private const val BYTES_PER_KB = 1024
private const val CACHE_FRACTION = 8

private val cache =
    object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / BYTES_PER_KB / CACHE_FRACTION).toInt()) {
        override fun sizeOf(
            key: String,
            value: Bitmap,
        ): Int = value.byteCount / BYTES_PER_KB
    }

@Composable
fun rememberPhoto(
    uri: Uri,
    maxSidePx: Int,
): State<PhotoState> {
    val context = LocalContext.current.applicationContext
    return produceState<PhotoState>(PhotoState.Loading, uri, maxSidePx) {
        val key = "$uri@$maxSidePx"
        val cached = cache.get(key)
        val bitmap = cached ?: withContext(Dispatchers.IO) { decodePhoto(context, uri, maxSidePx) }
        if (cached == null && bitmap != null) cache.put(key, bitmap)
        value = bitmap?.let { PhotoState.Ready(it.asImageBitmap()) } ?: PhotoState.Unreadable
    }
}

/** Uzun kenarı en az [maxSidePx] kalacak kadar küçültür, EXIF yönünü uygular; açılamazsa null döner. */
@Suppress("TooGenericExceptionCaught") // Yabancı sağlayıcı hataları açılamayan görsel sayılır.
fun decodePhoto(
    context: Context,
    uri: Uri,
    maxSidePx: Int,
): Bitmap? =
    try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds, maxSidePx) }
        val decoded = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        decoded?.let { rotate(it, readRotation(context, uri)) }
    } catch (e: IOException) {
        unreadable(e)
    } catch (e: CancellationException) {
        throw e
    } catch (e: RuntimeException) {
        // Başka uygulamanın içerik sağlayıcısı kendi hatasını herhangi bir çalışma zamanı türüyle iletebilir.
        unreadable(e)
    }

// Adres kişisel veri taşıyabildiği için kayda yazılmaz.
private fun unreadable(error: Exception): Bitmap? {
    Log.w(TAG, "Fotoğraf açılamadı: ${error.javaClass.simpleName}")
    return null
}

private fun sampleSize(
    bounds: BitmapFactory.Options,
    maxSidePx: Int,
): Int {
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSidePx) sample *= 2
    return sample
}

private fun readRotation(
    context: Context,
    uri: Uri,
): Int = context.contentResolver.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0

private fun rotate(
    bitmap: Bitmap,
    degrees: Int,
): Bitmap {
    if (degrees == 0) return bitmap
    val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}
