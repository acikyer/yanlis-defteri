package com.yanlisdefteri.app.report

import android.content.Context
import android.content.Intent
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.core.content.IntentCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.fixtureToday
import com.yanlisdefteri.app.testing.weeklyReport
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

// PdfDocument ve PdfRenderer yalnız gerçek Android'de çalışır.
@RunWith(AndroidJUnit4::class)
class ReportPdfDeviceTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun assertSingleA4Page(report: WeeklyReport) {
        val file = File(context.cacheDir, "device-test.pdf")
        file.writeBytes(renderReportPdf(context, report, fixtureToday))
        PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)).use { renderer ->
            assertEquals(1, renderer.pageCount)
            renderer.openPage(0).use { page ->
                assertEquals(595, page.width)
                assertEquals(842, page.height)
            }
        }
        file.delete()
    }

    @Test
    fun reportIsOneA4PageEvenWithLongTopicNames() {
        assertSingleA4Page(weeklyReport())
        assertSingleA4Page(weeklyReport(topics = List(MAX_WEAK_TOPICS) { TopicCount("a", "Çok uzun konu adı ".repeat(40), 9) }))
    }

    @Test
    fun sharedFileIsReadableThroughTheProvider() =
        runBlocking {
            val chooser = PdfReportExporter(context).shareIntent(weeklyReport(), fixtureToday)

            val send = checkNotNull(IntentCompat.getParcelableExtra(chooser, Intent.EXTRA_INTENT, Intent::class.java))
            val uri = checkNotNull(IntentCompat.getParcelableExtra(send, Intent.EXTRA_STREAM, Uri::class.java))
            assertEquals("${context.packageName}.files", uri.authority)
            val head = checkNotNull(context.contentResolver.openInputStream(uri)).use { it.readBytes() }
            assertEquals("%PDF", String(head.copyOf(4)))
        }
}
