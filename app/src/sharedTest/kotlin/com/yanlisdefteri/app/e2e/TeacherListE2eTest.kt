package com.yanlisdefteri.app.e2e

import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.paper.PdfReading
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.samples.SampleEntry
import com.yanlisdefteri.app.testing.system.onRobolectric
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

private const val NAVIGATION_MILLIS = 1_000L
private const val PDF_WAIT_MILLIS = 10_000L
private const val PDF_POLL_MILLIS = 20L

@RunWith(AndroidJUnit4::class)
class TeacherListE2eTest : AppE2eTest() {
    private fun waiting() = app.entries.filter { it.askTeacher }

    private fun openList() {
        launchNotebook()
        tap("Öğretmene sor listesi")
        shown("2 soru bekliyor")
    }

    private fun markFirstAsked(): SampleEntry {
        compose.onAllNodesWithText("Soruldu").onFirst().performClick()
        shown("1 soru bekliyor")
        return waiting().first()
    }

    @Test
    @Covers("OGR-01")
    fun backReturnsToTheNotebook() {
        openList()

        tap("Geri")

        shown("6 soru")
        absent("2 soru bekliyor")
    }

    @Test
    @Covers("OGR-03")
    fun askedQuestionLeavesTheListAndStaysInTheNotebook() {
        openList()

        val asked = markFirstAsked()

        absent(name(asked))
        shown(name(waiting()[1]))
        assertEquals(false, stored(asked).askTeacher)
        assertNotNull(stored(asked).askedAt)
        tap("Geri")
        assertListed(app.entries)
    }

    @Test
    @Covers("OGR-05")
    fun undoPutsTheAskedQuestionBack() {
        openList()
        val asked = markFirstAsked()

        click("Geri al")

        shown("2 soru bekliyor")
        shown(name(asked))
        assertEquals(true, stored(asked).askTeacher)
        assertNull(stored(asked).askedAt)
    }

    @Test
    @Covers("OGR-04")
    fun sendOpensThePreviewWithExactlyTheWaitingQuestions() {
        openList()

        if (!onRobolectric) {
            click("2 soruyu PDF yapıp gönder")
            shown("Önizleme")
            waitDescription("Sayfa 1 / 1")
            return
        }
        // Robolectric PdfRenderer çalıştıramaz; PDF hazırlanırken kare ilerletilmez, sayfa çizilmeden dosya okunur.
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("2 soruyu PDF yapıp gönder").performClick()
        compose.mainClock.advanceTimeBy(NAVIGATION_MILLIS)

        compose.onNodeWithText("Önizleme").assertExists()
        val text = previewPdfText()
        app.entries.forEach {
            val caption = "${it.book}, Test ${it.test}, soru ${it.questionNo}"
            assertEquals("$caption: $text", it.askTeacher, caption in text)
        }
    }

    private fun previewPdfText(): String {
        val cache = ApplicationProvider.getApplicationContext<YanlisDefteriApplication>().cacheDir

        fun pdfs() = cache.walk().filter { it.extension == "pdf" }.toList()
        val deadline = System.currentTimeMillis() + PDF_WAIT_MILLIS
        while (pdfs().isEmpty() && System.currentTimeMillis() < deadline) {
            compose.waitForIdle()
            Thread.sleep(PDF_POLL_MILLIS)
        }
        assertTrue("Önizleme PDF'i tek olmalı: ${pdfs()}", pdfs().size == 1)
        return PdfReading(pdfs().single()).pageTexts().flatten().joinToString(" ")
    }
}
