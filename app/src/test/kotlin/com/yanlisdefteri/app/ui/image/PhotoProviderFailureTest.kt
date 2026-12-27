package com.yanlisdefteri.app.ui.image

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteException
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.shadows.ShadowLog

private const val AUTHORITY = "baska.uygulama.bozuk"

class ThrowingProvider : ContentProvider() {
    var error: RuntimeException = IllegalArgumentException()

    override fun openFile(
        uri: Uri,
        mode: String,
    ): ParcelFileDescriptor = throw error

    override fun onCreate(): Boolean = true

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

// Hata atan sağlayıcı yalnız Robolectric'te kaydedilebildiği için sharedTest dışındadır.
@RunWith(AndroidJUnit4::class)
class PhotoProviderFailureTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun foreignProviderFailuresGiveNullAndAreLogged() {
        val provider = Robolectric.buildContentProvider(ThrowingProvider::class.java).create(AUTHORITY).get()
        val errors =
            listOf(
                IllegalArgumentException(),
                IllegalStateException(),
                UnsupportedOperationException(),
                SecurityException(),
                NullPointerException(),
                SQLiteException(),
            )

        errors.forEach { error ->
            provider.error = error
            ShadowLog.clear()

            assertNull(decodePhoto(context, Uri.parse("content://$AUTHORITY/1"), 100))
            assertTrue(ShadowLog.getLogsForTag("PhotoLoader").any { it.msg.endsWith(error.javaClass.simpleName) })
        }
    }
}
