package com.yanlisdefteri.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.io.File

private const val MAX_PIXELS = 4_000_000L
private const val CACHE_SHARE = 8
private const val CACHED_RATIOS = 256

internal data class ImageKey(
    val path: String,
    val modified: Long,
    val width: Int,
)

private data class FileKey(
    val path: String,
    val modified: Long,
)

/** Hedef genişliğe örnekleyerek çözer; çözülemeyen dosya için null döner. */
internal object QuestionImageLoader {
    private val cache =
        object : LruCache<ImageKey, Bitmap>((Runtime.getRuntime().maxMemory() / CACHE_SHARE).toInt()) {
            override fun sizeOf(
                key: ImageKey,
                value: Bitmap,
            ): Int = value.allocationByteCount
        }

    private val ratios = LruCache<FileKey, Float>(CACHED_RATIOS)

    fun key(
        path: String,
        width: Int,
    ) = ImageKey(path, File(path).lastModified(), width)

    fun cached(key: ImageKey): Bitmap? = cache.get(key)

    fun load(key: ImageKey): Bitmap? = cached(key) ?: decode(key)?.also { cache.put(key, it) }

    /** Yükseklik / genişlik; yalnız dosya başlığı okunur, okunamazsa null döner. */
    fun ratio(path: String): Float? {
        val key = FileKey(path, File(path).lastModified())
        return ratios.get(key)
            ?: bounds(path)?.let { it.outHeight.toFloat() / it.outWidth }?.also { ratios.put(key, it) }
    }

    private fun bounds(path: String): BitmapFactory.Options? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        if (File(path).isFile) BitmapFactory.decodeFile(path, bounds)
        return bounds.takeIf { it.outWidth > 0 && it.outHeight > 0 }
    }

    private fun decode(key: ImageKey): Bitmap? {
        val bounds = bounds(key.path) ?: return null
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, key.width) }
        return BitmapFactory.decodeFile(key.path, options)
    }

    fun sampleSize(
        width: Int,
        height: Int,
        targetWidth: Int,
    ): Int {
        var sample = 1
        while (width / (sample * 2) >= targetWidth) sample *= 2
        // Çok uzun görseller genişlik yetse de belleği doldurmasın.
        while ((width / sample).toLong() * (height / sample) > MAX_PIXELS) sample *= 2
        return sample
    }
}
