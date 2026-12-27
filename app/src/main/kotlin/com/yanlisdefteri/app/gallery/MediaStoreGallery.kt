package com.yanlisdefteri.app.gallery

import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import android.util.LruCache
import android.util.Size
import com.yanlisdefteri.app.ui.image.decodePhoto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext
import java.io.IOException

private const val TAG = "MediaStoreGallery"
private const val BYTES_PER_KB = 1024
private const val CACHE_FRACTION = 8
private const val THUMBNAIL_PARALLELISM = 4

class MediaStoreGallery(
    context: Context,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : MediaGallery {
    private val context = context.applicationContext
    private val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI

    // Hızlı kaydırmada yüzlerce küçük görsel birden açılıp belleği doldurmasın.
    private val thumbnailDispatcher = io.limitedParallelism(THUMBNAIL_PARALLELISM)
    private val cache =
        object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / BYTES_PER_KB / CACHE_FRACTION).toInt()) {
            override fun sizeOf(
                key: String,
                value: Bitmap,
            ): Int = value.byteCount / BYTES_PER_KB
        }

    @Suppress("TooGenericExceptionCaught") // Cihazın medya sağlayıcısı her türden çalışma zamanı hatası iletebilir.
    override suspend fun photoIds(): List<Long> =
        withContext(io) {
            try {
                queryIds()
            } catch (e: CancellationException) {
                throw e
            } catch (e: SecurityException) {
                throw e
            } catch (e: RuntimeException) {
                throw IOException("MediaStore sorgusu başarısız", e)
            }
        }

    private fun queryIds(): List<Long> {
        val order = "${MediaStore.Images.Media.DATE_ADDED} DESC, ${MediaStore.Images.Media._ID} DESC"
        val cursor =
            context.contentResolver.query(collection, arrayOf(MediaStore.Images.Media._ID), null, null, order)
                ?: throw IOException("MediaStore sorgusu boş döndü")
        return cursor.use {
            val column = it.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            buildList(it.count) { while (it.moveToNext()) add(it.getLong(column)) }
        }
    }

    override fun uriFor(id: Long): Uri = ContentUris.withAppendedId(collection, id)

    override fun changes(): Flow<Unit> =
        callbackFlow {
            val observer =
                object : ContentObserver(Handler(Looper.getMainLooper())) {
                    override fun onChange(selfChange: Boolean) {
                        trySend(Unit)
                    }
                }
            register(observer)
            awaitClose { context.contentResolver.unregisterContentObserver(observer) }
        }.conflate()

    // Bildirim alınamazsa liste yine açılır; yalnız kendiliğinden yenilenmez.
    @Suppress("TooGenericExceptionCaught") // Sağlayıcı kaydı farklı çalışma zamanı hataları verebilir.
    private fun register(observer: ContentObserver) {
        try {
            context.contentResolver.registerContentObserver(collection, true, observer)
        } catch (e: CancellationException) {
            throw e
        } catch (e: RuntimeException) {
            Log.w(TAG, "Galeri değişiklikleri izlenemiyor", e)
        }
    }

    override suspend fun thumbnail(
        uri: Uri,
        sizePx: Int,
    ): Bitmap? {
        val key = "$uri@$sizePx"
        return cache.get(key)
            ?: withContext(thumbnailDispatcher) { load(uri, sizePx) }?.also { cache.put(key, it) }
    }

    @Suppress("TooGenericExceptionCaught") // Küçük görsel üretilemezse hücre açılamadı diye gösterilir.
    private fun load(
        uri: Uri,
        sizePx: Int,
    ): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return decodePhoto(context, uri, sizePx)
        return try {
            context.contentResolver.loadThumbnail(uri, Size(sizePx, sizePx), null)
        } catch (_: IOException) {
            decodePhoto(context, uri, sizePx)
        } catch (e: CancellationException) {
            throw e
        } catch (e: RuntimeException) {
            Log.w(TAG, "Küçük görsel alınamadı: ${e.javaClass.simpleName}")
            null
        }
    }
}
