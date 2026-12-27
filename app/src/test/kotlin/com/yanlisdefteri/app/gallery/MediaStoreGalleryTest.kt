package com.yanlisdefteri.app.gallery

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Looper
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.io.IOException

private var rows: List<Long>? = emptyList()
private var requestedOrder: String? = null
private var queryError: RuntimeException? = null

class FakeMediaProvider : ContentProvider() {
    override fun onCreate() = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        queryError?.let { throw it }
        requestedOrder = sortOrder
        val ids = rows ?: return null
        return MatrixCursor(arrayOf(MediaStore.Images.Media._ID)).apply { ids.forEach { addRow(arrayOf(it)) } }
    }

    override fun getType(uri: Uri): String? = null

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? = null

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ) = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ) = 0
}

@RunWith(AndroidJUnit4::class)
class MediaStoreGalleryTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val gallery = MediaStoreGallery(context)

    private fun provide(ids: List<Long>?) {
        rows = ids
        queryError = null
        Robolectric.setupContentProvider(FakeMediaProvider::class.java, MediaStore.AUTHORITY)
    }

    @Test
    fun listsIdsNewestFirstAsQueried() =
        runTest {
            provide(listOf(9L, 4L, 2L))

            assertEquals(listOf(9L, 4L, 2L), gallery.photoIds())
            assertEquals("date_added DESC, _id DESC", requestedOrder)
            assertEquals("content://media/external/images/media/9", gallery.uriFor(9).toString())
        }

    @Test
    fun nullCursorIsAnError() {
        provide(null)

        assertThrows(IOException::class.java) { kotlinx.coroutines.runBlocking { gallery.photoIds() } }
    }

    @Test
    fun crashingProviderIsAnIoError() {
        provide(emptyList())
        queryError = NullPointerException()

        assertThrows(IOException::class.java) { kotlinx.coroutines.runBlocking { gallery.photoIds() } }
    }

    @Test
    fun reportsChangesInTheCollection() =
        runTest {
            val change = async { gallery.changes().first() }
            runCurrent()

            context.contentResolver.notifyChange(gallery.uriFor(1), null)
            shadowOf(Looper.getMainLooper()).idle()

            assertEquals(Unit, change.await())
        }

    @Test
    fun unreadableThumbnailIsNull() =
        runTest {
            assertNull(gallery.thumbnail(Uri.fromFile(File(context.cacheDir, "yok.jpg")), 100))
        }
}
