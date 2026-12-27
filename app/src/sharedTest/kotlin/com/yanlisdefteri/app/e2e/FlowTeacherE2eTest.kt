package com.yanlisdefteri.app.e2e

import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.e2e.paper.PaperE2eTest
import com.yanlisdefteri.app.e2e.paper.PrintedPdf
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.samples.SampleEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class FlowTeacherE2eTest : PaperE2eTest() {
    private fun markOnQuestionInfo(entry: SampleEntry) {
        launchNotebook()
        click("Sık liste")
        revealText(name(entry))
        click(name(entry))
        shown("Soru bilgisi")
        scrollClick("Öğretmene sor")
        click("Kaydet")
        waitGone("Soru bilgisi")
        waitUntil { stored(entry).askTeacher }
    }

    private fun sendAsPdf(count: Int): PrintedPdf {
        // Aynı adlı eski dosya yeni üretimi gizlemesin.
        File(context.cacheDir, "shared/paper").deleteRecursively()
        val pdf = PrintedPdf(awaitNewPdf { click("$count soruyu PDF yapıp gönder") })
        tap("Geri")
        shown("$count soru bekliyor")
        return pdf
    }

    private fun assertContainsExactly(
        expected: List<SampleEntry>,
        pdf: PrintedPdf,
    ) {
        assertEquals(ids(expected).sorted(), pdf.questionIds.sorted())
        assertEquals(expected.size, pdf.images.size)
    }

    @Test
    @Covers("AKIS-24")
    fun markedQuestionsBecomeThePdfAndAnAskedOneLeavesTheList() {
        val added = app.entries.first { !it.askTeacher }
        markOnQuestionInfo(added)
        val marked = app.entries.filter { it.askTeacher || it == added }
        launchNotebook()
        tap("Öğretmene sor listesi")
        shown("${marked.size} soru bekliyor")

        assertContainsExactly(marked, sendAsPdf(marked.size))

        compose.onAllNodesWithText("Soruldu").onFirst().performClick()
        shown("${marked.size - 1} soru bekliyor")
        val asked = marked.single { !stored(it).askTeacher }
        assertNotNull(stored(asked).askedAt)
        absent(name(asked))

        assertContainsExactly(marked - asked, sendAsPdf(marked.size - 1))
    }
}
