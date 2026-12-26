package com.yanlisdefteri.app.paper.export

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import java.io.File
import java.io.IOException
import java.io.OutputStream

internal const val SAVE_FOLDER = "Yanlış defteri"

internal enum class SaveKind(
    val directory: String,
    val mimeType: String,
) {
    PDF(Environment.DIRECTORY_DOWNLOADS, "application/pdf"),
    IMAGE(Environment.DIRECTORY_PICTURES, "image/png"),
}

/** Ortak klasöre yazılan tek dosya; [publish] edilmeyen kayıt [discard] ile silinir. */
internal interface SavedEntry {
    fun open(): OutputStream

    fun publish()

    fun discard()
}

internal fun createEntry(
    context: Context,
    kind: SaveKind,
    name: String,
): SavedEntry =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        MediaStoreEntry.insert(context.contentResolver, kind, name)
    } else {
        LegacyEntry(context, kind, name)
    }

@RequiresApi(Build.VERSION_CODES.Q)
private class MediaStoreEntry(
    private val resolver: ContentResolver,
    private val uri: Uri,
) : SavedEntry {
    override fun open(): OutputStream = resolver.openOutputStream(uri) ?: throw IOException("Dosya açılamadı")

    override fun publish() {
        val values = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
        if (resolver.update(uri, values, null, null) == 0) throw IOException("Kayıt tamamlanamadı")
    }

    override fun discard() {
        resolver.delete(uri, null, null)
    }

    companion object {
        fun insert(
            resolver: ContentResolver,
            kind: SaveKind,
            name: String,
        ): MediaStoreEntry {
            val collection =
                when (kind) {
                    SaveKind.PDF -> MediaStore.Downloads.EXTERNAL_CONTENT_URI
                    SaveKind.IMAGE -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                }
            val values =
                ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                    put(MediaStore.MediaColumns.MIME_TYPE, kind.mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${kind.directory}/$SAVE_FOLDER")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            val uri = resolver.insert(collection, values) ?: throw IOException("Kayıt oluşturulamadı")
            return MediaStoreEntry(resolver, uri)
        }
    }
}

/** Android 8-9: dosya doğrudan ortak klasöre yazılır ve medya taramasına verilir. */
private class LegacyEntry(
    private val context: Context,
    private val kind: SaveKind,
    name: String,
) : SavedEntry {
    private val file: File = reserve(name)

    override fun open(): OutputStream = file.outputStream()

    override fun publish() {
        MediaScannerConnection.scanFile(context, arrayOf(file.path), arrayOf(kind.mimeType), null)
    }

    override fun discard() {
        if (file.exists() && !file.delete()) throw IOException("Yarım dosya silinemedi")
    }

    // Var olan dosyanın üstüne yazmamak için "ad (2).uzantı" biçiminde boş ad ayrılır.
    private fun reserve(name: String): File {
        @Suppress("DEPRECATION")
        val folder = File(Environment.getExternalStoragePublicDirectory(kind.directory), SAVE_FOLDER)
        if (!folder.isDirectory && !folder.mkdirs()) throw IOException("Klasör oluşturulamadı")
        val base = name.substringBeforeLast('.')
        val extension = name.substringAfterLast('.')
        var candidate = File(folder, name)
        var copy = 1
        while (!candidate.createNewFile()) {
            copy++
            candidate = File(folder, "$base ($copy).$extension")
        }
        return candidate
    }
}
