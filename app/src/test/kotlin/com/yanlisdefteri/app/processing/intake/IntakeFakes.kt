package com.yanlisdefteri.app.processing.intake

import android.content.ContentProvider
import android.content.ContentValues
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.graphics.Bitmap
import android.net.Uri
import com.yanlisdefteri.data.queue.Enqueued
import com.yanlisdefteri.data.queue.NewPhoto
import com.yanlisdefteri.data.queue.PhotoIntake
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.Random

/** Kodla üretilen gürültülü PNG; [seed] dosyaları ayırt eder, boyutu tampondan büyüktür. */
fun imageBytes(seed: Long): ByteArray {
    val random = Random(seed)
    val pixels = IntArray(SIDE * SIDE) { random.nextInt() }
    val bitmap = Bitmap.createBitmap(pixels, SIDE, SIDE, Bitmap.Config.ARGB_8888)
    return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
}

fun contentUri(name: String): Uri = Uri.parse("content://test.images/$name")

/** Akış yerine null veren sağlayıcı. */
open class NullStreamProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun openAssetFile(
        uri: Uri,
        mode: String,
    ): AssetFileDescriptor? = null

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? = null

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}

class PngProvider : NullStreamProvider() {
    override fun getType(uri: Uri): String = "image/png"
}

class ThrowingTypeProvider : NullStreamProvider() {
    override fun getType(uri: Uri): String = error("tür okunamadı")
}

/** Her okumadan önce [beforeRead] çalıştırır. */
class ObservedStream(
    bytes: ByteArray,
    private val beforeRead: (requested: Int) -> Unit,
) : InputStream() {
    private val source = bytes.inputStream()

    override fun read(): Int = error("tek bayt okunmaz")

    override fun read(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int {
        beforeRead(length)
        return source.read(buffer, offset, length)
    }
}

private const val SIDE = 96

/** Gerçek alımın önüne zamanlama ve hata kancaları koyar. */
internal class HookedIntake(
    private val real: PhotoIntake,
) : PhotoIntake by real {
    val enqueued = mutableListOf<List<NewPhoto>>()
    var onEnqueue: suspend () -> Unit = {}
    var onRequeue: suspend () -> Unit = {}
    var onCleanup: suspend () -> Unit = {}

    override suspend fun deleteUnreferenced(files: List<String>) {
        onCleanup()
        real.deleteUnreferenced(files)
    }

    override suspend fun enqueue(
        photos: List<NewPhoto>,
        requestKey: String?,
    ): List<String> = enqueueRequest(photos, requestKey).ids

    override suspend fun enqueueRequest(
        photos: List<NewPhoto>,
        requestKey: String?,
    ): Enqueued {
        onEnqueue()
        enqueued += photos
        return real.enqueueRequest(photos, requestKey)
    }

    override suspend fun retry(photoId: String): Boolean {
        onRequeue()
        return real.retry(photoId)
    }
}
