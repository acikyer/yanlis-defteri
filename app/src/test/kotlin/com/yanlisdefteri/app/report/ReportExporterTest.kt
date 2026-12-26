package com.yanlisdefteri.app.report

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.fixtureToday
import com.yanlisdefteri.app.testing.weeklyReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowContentResolver
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream

@RunWith(AndroidJUnit4::class)
class ReportExporterTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val bytes = "%PDF-deneme".toByteArray()
    private val exporter = PdfReportExporter(context, Dispatchers.Unconfined) { _, _, _ -> bytes }

    // FileProvider kök klasörü süreç boyunca önbelleğe alır; her testin önbellek klasörü ayrıdır.
    @Before
    @After
    fun forgetProviderRoots() {
        val cache = FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }
        (cache.get(null) as MutableMap<*, *>).clear()
    }

    private suspend fun expectIOException(action: suspend () -> Unit) {
        try {
            action()
            fail("IOException bekleniyordu")
        } catch (expected: IOException) {
            assertTrue(expected.message.orEmpty().isNotEmpty())
        }
    }

    @Test
    fun savesTheRenderedBytesToTheChosenDocument() =
        runTest {
            val file = File(context.cacheDir, "secilen.pdf")

            exporter.save(Uri.fromFile(file), fixtureToday) { weeklyReport() }

            assertArrayEquals(bytes, file.readBytes())
        }

    @Test
    fun failedWriteRemovesTheHalfWrittenDocument() =
        runTest {
            val target = Uri.parse("content://ornek.test/belge/1")
            val provider = DeletingProvider()
            ShadowContentResolver.registerProviderInternal("ornek.test", provider)
            shadowOf(context.contentResolver).registerOutputStream(
                target,
                object : OutputStream() {
                    override fun write(b: Int) = throw IOException("Disk dolu")
                },
            )

            expectIOException { exporter.save(target, fixtureToday) { weeklyReport() } }

            assertEquals(listOf(target), provider.deleted)
        }

    @Test
    fun unreadableReportRemovesTheCreatedDocument() =
        runTest {
            val target = Uri.parse("content://ornek.test/belge/3")
            val provider = DeletingProvider()
            ShadowContentResolver.registerProviderInternal("ornek.test", provider)

            expectIOException { exporter.save(target, fixtureToday) { throw IOException("Karne okunamadı") } }

            assertEquals(listOf(target), provider.deleted)
        }

    private fun provider(): DeletingProvider =
        DeletingProvider().also { ShadowContentResolver.registerProviderInternal("ornek.test", it) }

    @Test
    fun failureBeforeWritingKeepsAnExistingDocument() =
        runTest {
            val target = Uri.parse("content://ornek.test/belge/4")
            val provider = provider().apply { size = 1_000L }

            expectIOException { exporter.save(target, fixtureToday) { throw IOException("Karne okunamadı") } }

            assertEquals(emptyList<Uri>(), provider.deleted)
        }

    @Test
    fun documentOfUnknownStateIsNotDeleted() =
        runTest {
            val target = Uri.parse("content://ornek.test/belge/5")
            val provider = provider().apply { failQuery = true }

            expectIOException { exporter.save(target, fixtureToday) { throw IOException("Karne okunamadı") } }

            assertEquals(emptyList<Uri>(), provider.deleted)
        }

    @Test
    fun documentIsNotOpenedBeforeThePdfIsReady() =
        runTest {
            val file = File(context.cacheDir, "dolu.pdf").apply { writeText("eski") }
            val failing = PdfReportExporter(context, Dispatchers.Unconfined) { _, _, _ -> throw IOException("Çizilemedi") }

            expectIOException { failing.save(Uri.fromFile(file), fixtureToday) { weeklyReport() } }

            assertEquals("eski", file.readText())
        }

    @Test
    fun saveReturnsTheDocumentName() =
        runTest {
            val target = Uri.parse("content://ornek.test/belge/6")
            provider().displayName = "karne (1).pdf"
            shadowOf(context.contentResolver).registerOutputStream(target, ByteArrayOutputStream())

            assertEquals("karne (1).pdf", exporter.save(target, fixtureToday) { weeklyReport() })
        }

    @Test
    fun nameQueryFailureDoesNotFailTheSave() =
        runTest {
            val target = Uri.parse("content://ornek.test/belge/7")
            val provider = provider().apply { failQuery = true }
            val written = ByteArrayOutputStream()
            shadowOf(context.contentResolver).registerOutputStream(target, written)

            assertNull(exporter.save(target, fixtureToday) { weeklyReport() })
            assertArrayEquals(bytes, written.toByteArray())
            assertEquals(emptyList<Uri>(), provider.deleted)
        }

    @Test
    fun shareIntentGrantsReadAccessToThePdfInTheSharedCache() =
        runTest {
            val chooser = exporter.shareIntent(weeklyReport(), fixtureToday)

            assertEquals(Intent.ACTION_CHOOSER, chooser.action)
            val send = checkNotNull(IntentCompat.getParcelableExtra(chooser, Intent.EXTRA_INTENT, Intent::class.java))
            val uri = checkNotNull(IntentCompat.getParcelableExtra(send, Intent.EXTRA_STREAM, Uri::class.java))
            assertEquals(Intent.ACTION_SEND, send.action)
            assertEquals("application/pdf", send.type)
            assertNotEquals(0, send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION)
            assertEquals(uri, checkNotNull(send.clipData).getItemAt(0).uri)
            assertEquals("content://${context.packageName}.files/shared/report/haftalik-karne-2026-12-21.pdf", uri.toString())
            val shared = File(context.cacheDir, "shared/report")
            assertArrayEquals(bytes, File(shared, "haftalik-karne-2026-12-21.pdf").readBytes())
            assertEquals(1, shared.list()?.size)
        }

    @Test
    fun renderFailureLeavesNoSharedFile() =
        runTest {
            val failing = PdfReportExporter(context, Dispatchers.Unconfined) { _, _, _ -> throw IOException("Çizilemedi") }

            expectIOException { failing.shareIntent(weeklyReport(), fixtureToday) }

            assertFalse(File(context.cacheDir, "shared/report/haftalik-karne-2026-12-21.pdf").exists())
        }
}
