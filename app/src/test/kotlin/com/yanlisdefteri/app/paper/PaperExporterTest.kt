package com.yanlisdefteri.app.paper

import android.Manifest
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import android.os.ParcelFileDescriptor
import com.yanlisdefteri.app.paper.export.MediaStorePaperExporter
import com.yanlisdefteri.app.paper.export.needsStoragePermission
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/** MediaStore yerine geçer; eklenen kayıtları ve yazılan dosyaları tutar. */
class FakeMediaProvider : ContentProvider() {
    val entries = LinkedHashMap<Uri, ContentValues>()
    val files = HashMap<Uri, File>()
    var failingEntry = 0
    private var inserted = 0

    override fun onCreate() = true

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri {
        val created = Uri.withAppendedPath(uri, (++inserted).toString())
        entries[created] = ContentValues(values)
        files[created] = File.createTempFile("media", null)
        return created
    }

    override fun openFile(
        uri: Uri,
        mode: String,
    ): ParcelFileDescriptor {
        if (uri.lastPathSegment == failingEntry.toString()) throw FileNotFoundException("disk dolu")
        return ParcelFileDescriptor.open(files.getValue(uri), ParcelFileDescriptor.MODE_READ_WRITE)
    }

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int {
        entries.getValue(uri).putAll(values)
        return 1
    }

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = if (entries.remove(uri) != null) 1 else 0

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null
}

@RunWith(RobolectricTestRunner::class)
class PaperExporterTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var provider: FakeMediaProvider

    @Before
    fun register() {
        provider = Robolectric.buildContentProvider(FakeMediaProvider::class.java).create("media").get()
    }

    private val renderer =
        PdfPageRenderer { _, _, width -> Bitmap.createBitmap(width, 3508, Bitmap.Config.ARGB_8888) }

    private fun exporter(pages: PdfPageRenderer = renderer) = MediaStorePaperExporter(context, pages, Dispatchers.Default)

    private fun pdf(pages: Int = 2): PaperPdf {
        val file = folder.newFile().apply { writeText("%PDF içerik") }
        return PaperPdf(file, "Deneme 25.12.2026.pdf", pages, file.length())
    }

    @Test
    fun savesPdfToDownloads() =
        runBlocking {
            val pdf = pdf()

            val result = exporter().savePdf(pdf)

            assertEquals(SaveResult.Saved("İndirilenler/Yanlış defteri", 1), result)
            val (uri, values) = provider.entries.entries.single()
            assertTrue(uri.toString().contains("downloads"))
            assertEquals(pdf.displayName, values.getAsString("_display_name"))
            assertEquals("application/pdf", values.getAsString("mime_type"))
            assertEquals("Download/Yanlış defteri", values.getAsString("relative_path"))
            assertEquals(0, values.getAsInteger("is_pending"))
            assertArrayEquals(pdf.file.readBytes(), provider.files.getValue(uri).readBytes())
        }

    @Test
    fun savesEveryPageAsFullSizePng() =
        runBlocking {
            val result = exporter().saveImages(pdf())

            assertEquals(SaveResult.Saved("Galeri/Yanlış defteri", 2), result)
            val names = provider.entries.values.map { it.getAsString("_display_name") }
            assertEquals(listOf("Deneme 25.12.2026 1.png", "Deneme 25.12.2026 2.png"), names)
            assertTrue(provider.entries.values.all { it.getAsString("relative_path") == "Pictures/Yanlış defteri" })
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(provider.files.getValue(provider.entries.keys.first()).path, options)
            assertEquals(2480 to 3508, options.outWidth to options.outHeight)
        }

    @Test
    fun failureRemovesEveryPartialEntry() =
        runBlocking {
            provider.failingEntry = 2

            assertEquals(SaveResult.Failed, exporter().saveImages(pdf()))
            assertTrue(provider.entries.isEmpty())
        }

    @Test
    fun renderErrorsFailAndCancellationPropagates() {
        fun failingOnSecond(error: Exception) =
            PdfPageRenderer { file, page, width ->
                if (page == 1) throw error
                renderer.render(file, page, width)
            }

        val failed = runBlocking { exporter(failingOnSecond(IOException("bozuk"))).saveImages(pdf()) }
        assertEquals(SaveResult.Failed, failed)
        assertTrue(provider.entries.isEmpty())

        assertThrows(CancellationException::class.java) {
            runBlocking { exporter(failingOnSecond(CancellationException("iptal"))).saveImages(pdf()) }
        }
        assertTrue(provider.entries.isEmpty())
    }

    @Test
    fun modernAndroidNeedsNoPermission() {
        assertFalse(needsStoragePermission(context))
    }

    @Test
    @Config(sdk = [28])
    fun oldAndroidWritesPublicFileWithoutOverwriting() =
        runBlocking {
            assertTrue(needsStoragePermission(context))
            shadowOf(context as Application).grantPermissions(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            assertFalse(needsStoragePermission(context))
            val pdf = pdf()

            exporter().savePdf(pdf)
            exporter().savePdf(pdf)

            val saved = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Yanlış defteri")
            assertEquals(listOf("Deneme 25.12.2026 (2).pdf", "Deneme 25.12.2026.pdf"), saved.list().orEmpty().sorted())
            assertArrayEquals(pdf.file.readBytes(), File(saved, pdf.displayName).readBytes())
        }

    @Test
    @Config(sdk = [28])
    fun oldAndroidRemovesPartialFiles() =
        runBlocking {
            val missing = PaperPdf(File(folder.root, "yok.pdf"), "Yok 25.12.2026.pdf", 1, 0)

            assertEquals(SaveResult.Failed, exporter().savePdf(missing))
            val saved = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Yanlış defteri")
            assertEquals(emptyList<String>(), saved.list().orEmpty().toList())
        }
}
