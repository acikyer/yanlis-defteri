package com.yanlisdefteri.app.testing

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import org.robolectric.Robolectric
import java.io.File

private const val AUTHORITY = "baska.uygulama.kaynak"

class ForeignProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun openFile(
        uri: Uri,
        mode: String,
    ): ParcelFileDescriptor {
        val file = File(checkNotNull(context).cacheDir, checkNotNull(uri.lastPathSegment))
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String? = null

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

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

/** Başka uygulamanın paylaştığı dosyalar; Robolectric'te sahte sağlayıcıdan okunur. */
class ForeignSources : AutoCloseable {
    private val context: Context = ApplicationProvider.getApplicationContext()

    init {
        Robolectric.buildContentProvider(ForeignProvider::class.java).create(AUTHORITY)
    }

    fun images(count: Int): List<Uri> = List(count) { uriOf(drawnPhoto(it + 1)) }

    /** Her sayfasında ayrı bir soru olan PDF. */
    override fun close() = Unit

    private fun uriOf(file: File): Uri = Uri.parse("content://$AUTHORITY/${file.name}")
}
