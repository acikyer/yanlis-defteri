package com.yanlisdefteri.app.pdf

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteException
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric

private const val AUTHORITY = "baska.uygulama.pdf"

class CrashingPdfProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun openFile(
        uri: Uri,
        mode: String,
    ): ParcelFileDescriptor = throw NullPointerException()

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = throw SQLiteException()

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
class PdfProviderFailureTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val uri: Uri = Uri.parse("content://$AUTHORITY/dosya.pdf")

    private fun provide() {
        Robolectric.buildContentProvider(CrashingPdfProvider::class.java).create(AUTHORITY)
    }

    @Test
    fun crashingProviderIsReportedAsMissing() {
        provide()
        val reader = RendererPdfReader(context, Dispatchers.Unconfined)

        val error = assertThrows(PdfOpenException::class.java) { runBlocking { reader.open(uri) } }

        assertEquals(PdfProblem.MISSING, error.problem)
    }

    @Test
    fun crashingNameQueryFallsBackToTheFileName() {
        provide()

        assertEquals("dosya.pdf", pdfDisplayName(context, uri))
    }
}
