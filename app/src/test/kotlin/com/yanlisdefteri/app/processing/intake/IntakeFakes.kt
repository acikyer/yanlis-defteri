package com.yanlisdefteri.app.processing.intake

import android.content.ContentProvider
import android.content.ContentValues
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.graphics.Bitmap
import android.net.Uri
import com.yanlisdefteri.core.model.Subject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.Random

data class Enqueued(
    val files: List<File>,
    val subject: Subject?,
    val replacesPhotoId: Long?,
)

class FakeIntakeStore(
    private val directory: File,
) : PhotoIntakeStore {
    private var nextFile = 0
    val enqueued = mutableListOf<Enqueued>()
    val forced = mutableListOf<Long>()
    val requeued = mutableListOf<Long>()
    var onEnqueue: suspend () -> Unit = {}
    var onRequeue: suspend () -> Unit = {}

    override suspend fun newPhotoFile(): File = File(directory, "photo${nextFile++}.jpg")

    override suspend fun enqueue(
        files: List<File>,
        subject: Subject?,
        replacesPhotoId: Long?,
    ): List<Long> {
        onEnqueue()
        enqueued += Enqueued(files, subject, replacesPhotoId)
        return files.indices.map { it + 1L }
    }

    override suspend fun requeueForced(id: Long) {
        onRequeue()
        forced += id
    }

    override suspend fun requeue(id: Long) {
        onRequeue()
        requeued += id
    }
}

/** Kodla üretilen gürültülü PNG; [seed] dosyaları ayırt eder, boyutu tampondan büyüktür. */
fun imageBytes(seed: Long): ByteArray {
    val random = Random(seed)
    val pixels = IntArray(SIDE * SIDE) { random.nextInt() }
    val bitmap = Bitmap.createBitmap(pixels, SIDE, SIDE, Bitmap.Config.ARGB_8888)
    return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
}

fun contentUri(name: String): Uri = Uri.parse("content://test.images/$name")

/** Akış yerine null veren sağlayıcı. */
class NullStreamProvider : ContentProvider() {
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
