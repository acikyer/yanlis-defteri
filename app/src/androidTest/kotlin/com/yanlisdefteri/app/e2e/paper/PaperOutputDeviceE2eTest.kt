package com.yanlisdefteri.app.e2e.paper

import android.content.ContentUris
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.provider.MediaStore
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.pdf.PdfInspector
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.app.testing.seed.Seeded
import com.yanlisdefteri.app.testing.system.IntentStubs
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread
import kotlin.math.abs

private const val SYSTEM_WAIT_MS = 30_000L
private const val FROZEN_MS = 2_000L
private const val SPOOLER = "com.android.printspooler"

/** Gerçek PdfRenderer, MediaStore ve yazdırma ekranı isteyen satırlar. */
@RunWith(AndroidJUnit4::class)
class PaperOutputDeviceE2eTest : PaperE2eTest() {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun preview(count: Int = 2) =
        run {
            openPaper(app.entries.take(count))
            awaitNewPdf { click("Önizle") }
        }

    @Test
    fun renderedPagesAreA4AndTheirCodesReadBack() {
        openPaper()
        val order = rowNames().map(::idOf)
        listOf("İki sütun", "Çözüm boşluklu", "Kesilebilir").forEach { layout ->
            scrollClick(layout)
            val file = awaitNewPdf { click("Önizle") }
            PdfInspector(file).use { pdf ->
                val pages = 0 until pdf.pageCount
                // Sayfa 595,276 x 841,89 puntodur; telefon kesirli ölçüyü tam sayıya indirir.
                pages.map(pdf::pageSize).forEach { assertTrue("$it", it.width == 595 && it.height in 841..842) }
                val read = pages.flatMap { pdf.qrCodes(it) }.map { it.substringAfterLast(':') }
                assertEquals(layout, order.sorted(), read.sorted())
            }
            tap("Geri")
        }
    }

    @Test
    @Seeded(Seed.FULL)
    @Covers("AKIS-18")
    fun mainThreadKeepsAnsweringWhileTwentyQuestionsArePrinted() {
        val chosen = app.entries.take(20)
        chosen.forEach { writePhoto(app.data.files.file(stored(it).imageFile)) }
        openPaper(chosen)
        val longest = AtomicLong()
        val running = AtomicBoolean(true)
        val watcher =
            thread {
                while (running.get()) {
                    val start = System.nanoTime()
                    instrumentation.runOnMainSync {}
                    longest.accumulateAndGet((System.nanoTime() - start) / 1_000_000, ::maxOf)
                    Thread.yield()
                }
            }

        val file = awaitNewPdf { click("Önizle") }
        running.set(false)
        watcher.join()

        assertTrue("${file.length()}", file.length() <= 10L * 1024 * 1024)
        assertTrue("Ana iş parçacığı ${longest.get()} ms yanıt vermedi", longest.get() < FROZEN_MS)
    }

    private fun saved(
        collection: Uri,
        name: String,
    ): List<Uri> {
        val query = "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?"
        val cursor =
            context.contentResolver.query(collection, arrayOf(MediaStore.MediaColumns._ID), query, arrayOf(name), null)
        return checkNotNull(cursor).use {
            generateSequence { if (it.moveToNext()) ContentUris.withAppendedId(collection, it.getLong(0)) else null }.toList()
        }
    }

    private fun bytes(uri: Uri) = checkNotNull(context.contentResolver.openInputStream(uri)).use { it.readBytes() }

    @Test
    @Covers("ONI-04")
    fun pdfIsSavedToDownloadsAndTheFolderIsNamed() {
        val file = preview()

        click("PDF")

        waitText("PDF kaydedildi: İndirilenler/Yanlış defteri")
        val name = file.name.removeSuffix(".pdf") + "%.pdf"
        val entry = saved(MediaStore.Downloads.EXTERNAL_CONTENT_URI, name).last()
        assertArrayEquals(file.readBytes(), bytes(entry))
        context.contentResolver.delete(entry, null, null)
    }

    @Test
    @Covers("ONI-05")
    fun everyPageIsSavedAsAFullSizeImage() {
        val file = preview()
        val pages = PrintedPdf(file).pages.size

        click("Görsel")

        compose.waitUntil(SYSTEM_WAIT_MS) {
            runCatching {
                compose.onNodeWithText("$pages görsel kaydedildi: Galeri/Yanlış defteri").assertExists()
            }.isSuccess
        }
        val name = file.name.removeSuffix(".pdf") + " %.png"
        val images = saved(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, name)
        assertEquals(pages, images.size)
        images.forEach { uri ->
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val data = bytes(uri)
            BitmapFactory.decodeByteArray(data, 0, data.size, options)
            assertEquals(2480 to 3508, options.outWidth to options.outHeight)
            context.contentResolver.delete(uri, null, null)
        }
    }

    private fun colouredPixels(): Int {
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val hsv = FloatArray(3)
        var count = 0
        for (x in 0 until bitmap.width step 4) {
            for (y in 0 until bitmap.height step 4) {
                val pixel = bitmap.getPixel(x, y)
                Color.colorToHSV(pixel, hsv)
                // Yalnız testin boyadığı saf kırmızı sayılır; tema renkleri sayılmaz.
                if (hsv[1] > 0.95f && abs(Color.red(pixel) - 255) < 8 && Color.green(pixel) < 8) count++
            }
        }
        return count
    }

    @Test
    @Covers("ONI-06")
    fun greyPrintTurnsThePreviewGreyAndBack() {
        val red = android.graphics.Bitmap.createBitmap(600, 800, android.graphics.Bitmap.Config.ARGB_8888)
        red.eraseColor(Color.RED)
        val file = app.data.files.file(stored(app.entries.first()).imageFile)
        file.outputStream().use { red.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        preview(1)
        compose.waitUntil(SYSTEM_WAIT_MS) { colouredPixels() > 0 }

        click("Gri baskı")
        compose.onNodeWithText("Gri baskı").assertIsOn()
        compose.waitUntil(SYSTEM_WAIT_MS) { colouredPixels() == 0 }

        click("Gri baskı")
        compose.onNodeWithText("Gri baskı").assertIsOff()
        compose.waitUntil(SYSTEM_WAIT_MS) { colouredPixels() > 0 }
    }

    @Test
    @Covers("ONI-03")
    fun printOpensTheSystemPrintScreenWithAnA4Job() = printOpensTheSystemScreen(preview())

    private fun printOpensTheSystemScreen(file: File) {
        val device = UiDevice.getInstance(instrumentation)

        click("Yazdır")

        try {
            assertTrue("Yazdırma ekranı açılmadı", device.wait(Until.hasObject(By.pkg(SPOOLER)), SYSTEM_WAIT_MS))
            val job =
                context
                    .getSystemService(PrintManager::class.java)
                    .printJobs
                    .last { it.info.label == file.name }
            assertEquals(
                PrintAttributes.MediaSize.ISO_A4.id,
                job.info.attributes.mediaSize
                    ?.id,
            )
        } finally {
            device.pressBack()
        }
    }

    @Test
    @Covers("AKIS-19")
    fun shareAndPrintOpenSystemScreensWithTheProducedPdf() {
        val file = preview()
        Intents.init()
        try {
            IntentStubs.share()
            // Sanal telefonda WhatsApp yoktur; düğme genel paylaşma penceresini açmalıdır.
            click("WhatsApp’la gönder")
            val chooser = awaitIntent(hasAction(Intent.ACTION_CHOOSER))

            @Suppress("DEPRECATION")
            val send = checkNotNull(chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT))
            assertEquals(Intent.ACTION_SEND, send.action)
            assertEquals("application/pdf", send.type)
            assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
            @Suppress("DEPRECATION")
            assertArrayEquals(file.readBytes(), bytes(checkNotNull(send.getParcelableExtra(Intent.EXTRA_STREAM))))
        } finally {
            Intents.release()
        }

        printOpensTheSystemScreen(file)
    }
}
