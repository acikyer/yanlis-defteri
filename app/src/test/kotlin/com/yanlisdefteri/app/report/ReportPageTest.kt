package com.yanlisdefteri.app.report

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.designTopics
import com.yanlisdefteri.app.testing.fixtureToday
import com.yanlisdefteri.app.testing.weeklyReport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

// Robolectric PdfDocument çalıştıramaz; burada aynı çizim bitmap üstünde denetlenir, gerçek PDF cihaz testindedir.
@RunWith(AndroidJUnit4::class)
class ReportPageTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val longName = "Üslü ifadelerde çarpma ve bölme işlemleri ile bilimsel gösterim problemleri ".repeat(3).trim()

    private fun draw(
        name: String,
        report: WeeklyReport,
    ): Bitmap {
        val bitmap = createBitmap(PAGE_WIDTH * 2, PAGE_HEIGHT * 2)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        canvas.scale(2f, 2f)
        ReportPage(context, report, weeksAgo(report.weekStart, fixtureToday)).draw(canvas)
        val directory = File("build/screenshots").apply { mkdirs() }
        File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return bitmap
    }

    private fun topics(report: WeeklyReport) = PdfTopics(PdfStyle(context), context.resources, report.weakTopics)

    @Test
    fun drawsInsideTheMargins() {
        val page = draw("report-pdf-page", weeklyReport())

        for (x in 0 until page.width) {
            assertEquals(Color.WHITE, page.getPixel(x, 10))
            assertEquals(Color.WHITE, page.getPixel(x, page.height - 10))
        }
        assertEquals(Color.WHITE, page.getPixel(20, page.height / 2))
        assertEquals(Color.WHITE, page.getPixel(page.width - 20, page.height / 2))
    }

    @Test
    fun longTopicNamesWrapWithoutBeingCut() {
        val report = weeklyReport(topics = listOf(TopicCount("a", longName, 120), TopicCount("b", longName, 4)))

        val (scale, names) = topics(report).fit(300f)

        assertEquals(1f, scale)
        for (name in names) {
            assertTrue(name.lineCount > 1)
            assertEquals(longName.length, name.getLineEnd(name.lineCount - 1))
            assertTrue((0 until name.lineCount).all { name.getEllipsisCount(it) == 0 })
        }
        draw("report-pdf-long", report)
    }

    @Test
    fun absurdlyLongNamesShrinkToStayOnOnePage() {
        val huge = longName.repeat(6)
        val report = weeklyReport(topics = List(MAX_WEAK_TOPICS) { TopicCount("a", huge, 3) })

        val (scale, names) = topics(report).fit(300f)

        assertTrue(scale < 1f)
        assertTrue(names.sumOf { it.height } * scale <= 300f)
        assertTrue(names.all { it.getLineEnd(it.lineCount - 1) == huge.length })
    }

    @Test
    fun drawsWithoutPreviousWeekTopicsOrCounts() {
        val empty = weeklyReport(newMistakes = 0, solved = 0, topics = emptyList(), previous = null)

        val page = draw("report-pdf-empty", empty)

        // Önceki hafta yoksa ikinci çubuk satırı, konu yoksa konu satırları çizilmez.
        val withPrevious = draw("report-pdf-empty-previous", empty.copy(previous = WeekCounts(0, 0)))
        val withTopics = draw("report-pdf-empty-topics", empty.copy(weakTopics = designTopics))
        assertFalse(page.sameAs(withPrevious))
        assertFalse(page.sameAs(withTopics))
        assertTrue(lastInkRow(page) > PAGE_HEIGHT)
        assertTrue(inkPixels(page) in 1 until inkPixels(withTopics))
    }

    // Alt bilgi dışındaki son boyalı satır sayfanın altına yakın olmalı.
    private fun lastInkRow(page: Bitmap): Int =
        (page.height - 1 downTo 0).first { y -> (0 until page.width).any { x -> page.getPixel(x, y) != Color.WHITE } }

    private fun inkPixels(page: Bitmap): Int {
        val pixels = IntArray(page.width * page.height)
        page.getPixels(pixels, 0, page.width, 0, 0, page.width, page.height)
        return pixels.count { it != Color.WHITE }
    }
}
