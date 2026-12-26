package com.yanlisdefteri.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.io.File

private const val MAX_PIXELS = 4_000_000L
private const val CACHE_SHARE = 8

internal data class ImageKey(
    val path: String,
    val modified: Long,
    val width: Int,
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

    fun key(
        path: String,
        width: Int,
    ) = ImageKey(path, File(path).lastModified(), width)

    fun cached(key: ImageKey): Bitmap? = cache.get(key)

    fun load(key: ImageKey): Bitmap? = cached(key) ?: decode(key)?.also { cache.put(key, it) }

    private fun decode(key: ImageKey): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        if (File(key.path).isFile) BitmapFactory.decodeFile(key.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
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
