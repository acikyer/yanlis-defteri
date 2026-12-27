package com.yanlisdefteri.app.e2e

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.onNodeWithText
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.report.DeletingProvider
import com.yanlisdefteri.app.report.PdfReportExporter
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.app.testing.seed.Seeded
import com.yanlisdefteri.app.ui.report.ReportDependencies
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowContentResolver
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

private const val AUTHORITY = "secici.test"

// Robolectric PdfDocument çalıştıramaz: PDF baytları sahtedir, gerçek çizim cihaz testindedir.
@RunWith(AndroidJUnit4::class)
@Seeded(Seed.EMPTY)
class OutputE2eTest : SettingsE2eBase() {
    private val provider = DeletingProvider()
    private val target = Uri.parse("content://$AUTHORITY/belge/1")
    private val pdf = "%PDF-deneme".toByteArray()

    @Before
    fun setUp() {
        Intents.init()
        ShadowContentResolver.registerProviderInternal(AUTHORITY, provider)
        // FileProvider kök klasörü süreç boyunca önbelleğe alır; her testin önbellek klasörü ayrıdır.
        val cache = FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }
        (cache.get(null) as MutableMap<*, *>).clear()
        val real = app.container.reportDependencies
        val exporter = PdfReportExporter(application) { _, _, _ -> pdf }
        override("reportDependencies", ReportDependencies(real.source, exporter, real.today))
    }

    @After
    fun tearDown() {
        Intents.release()
    }

    private fun picks(action: String) {
        val result = Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(target))
        intending(hasAction(action)).respondWith(result)
    }

    private fun openReport() {
        app.seedNotebook()
        launchSettings()
        pressText("Haftalık karneler")
        pressDescription("Bu hafta:")
        waitText("Karneyi PDF yap")
    }

    @Test
    @Covers("KRN-04")
    fun makingThePdfSavesItAndSaysWhere() {
        picks(Intent.ACTION_CREATE_DOCUMENT)
        provider.displayName = "karne-aralik.pdf"
        val written = ByteArrayOutputStream()
        shadowOf(application.contentResolver).registerOutputStream(target, written)
        openReport()

        pressText("Karneyi PDF yap")

        waitText("karne-aralik.pdf kaydedildi.")
        assertArrayEquals(pdf, written.toByteArray())
    }

    @Test
    @Covers("KRN-02")
    fun shareOpensTheChooserWithTheReportPdf() {
        intending(hasAction(Intent.ACTION_CHOOSER))
            .respondWith(Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null))
        openReport()

        pressDescription("PDF olarak paylaş")

        waitUntil { Intents.getIntents().any { it.action == Intent.ACTION_CHOOSER } }
        val chooser = Intents.getIntents().single { it.action == Intent.ACTION_CHOOSER }
        val send = checkNotNull(IntentCompat.getParcelableExtra(chooser, Intent.EXTRA_INTENT, Intent::class.java))
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("application/pdf", send.type)
        val uri = checkNotNull(IntentCompat.getParcelableExtra(send, Intent.EXTRA_STREAM, Uri::class.java))
        val name = "haftalik-karne-${Weeks(app.today).thisMonday}.pdf"
        assertEquals(name, uri.lastPathSegment)
        val shared = File(application.cacheDir, "shared/report/$name")
        assertArrayEquals(pdf, shared.readBytes())
    }

    @Test
    @Covers("AYR-15")
    fun cancellingABackupStopsItAndLeavesNoHalfFile() {
        app.seedNotebook()
        picks(Intent.ACTION_CREATE_DOCUMENT)
        val writing = CountDownLatch(1)
        val release = CountDownLatch(1)
        val written = ByteArrayOutputStream()
        shadowOf(application.contentResolver).registerOutputStream(
            target,
            object : ByteArrayOutputStream() {
                override fun write(
                    b: ByteArray,
                    off: Int,
                    len: Int,
                ) {
                    written.write(b, off, len)
                    writing.countDown()
                    check(release.await(10, TimeUnit.SECONDS))
                }
            },
        )
        launchSettings()
        pressText("Yedek al")
        waitText("Yedek alınıyor")
        assertTrue(writing.await(10, TimeUnit.SECONDS))
        val copied = written.size()

        pressText("İptal")
        waitText("İptal ediliyor")
        release.countDown()

        waitUntil { provider.deleted == listOf(target) }
        waitGone("İptal ediliyor")
        compose.onNodeWithText("Yedek alındı").assertDoesNotExist()
        compose.onNodeWithText("Henüz yedek alınmadı").assertExists()
        assertEquals(copied, written.size())
        assertTrue(
            File(application.cacheDir, "backup")
                .list()
                .orEmpty()
                .isEmpty(),
        )
        assertNull(
            runBlocking {
                app.data.settings.settings
                    .first()
                    .lastBackupAt
            }?.takeIf { it > 0 },
        )
    }
}
