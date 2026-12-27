package com.yanlisdefteri.app.e2e

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.samples.SampleEntry
import com.yanlisdefteri.core.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

internal const val SEARCH_HINT = "Ders, konu, kitap, test ya da hata nedeni yaz. Örneğin: deneme, olasılık, dikkatsizlik."

@RunWith(AndroidJUnit4::class)
class SearchE2eTest : AppE2eTest() {
    private fun openSearch() {
        launchNotebook()
        tap("Ara")
        shown(SEARCH_HINT)
    }

    private fun type(query: String) {
        compose.onNode(hasSetTextAction()).performTextReplacement(query)
        compose.waitForIdle()
    }

    private fun assertFinds(
        query: String,
        filter: (SampleEntry) -> Boolean,
    ) {
        val expected = app.entries.filter(filter)
        assertTrue("Sorguya uyan örnek olmalı: $query", expected.isNotEmpty())
        type(query)
        shown("${expected.size} soru bulundu. Ders, konu, kitap, test ve hata nedeninde arar.")
        expected.forEach {
            revealText(name(it))
            shown(name(it))
        }
        // Başlık yalnız eşleşen satırlarda yazar; liste 6 örnekle tek sayfaya yakındır.
        (app.entries - expected.toSet()).forEach {
            assertEquals(query, 0, compose.onAllNodesWithText(name(it)).fetchSemanticsNodes().size)
        }
    }

    @Test
    @Covers("ARA-01")
    fun backReturnsToTheNotebook() {
        openSearch()

        tap("Geri")

        shown("6 soru")
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
    }

    @Test
    @Covers("ARA-02")
    fun typingSearchesSubjectTopicBookTestAndReason() {
        openSearch()

        assertFinds("fen bil") { it.subject == Subject.SCIENCE }
        assertFinds("üçgen") { it.topic == "Üçgenler" }
        assertFinds("konu testleri") { it.book == "Konu Testleri B" }
        assertFinds("test 2") { it.test == 2 }
        assertFinds("dikkatsizlik") { it.reason == "Dikkatsizlik" }
    }

    @Test
    @Covers("ARA-02")
    fun dottedAndDotlessIAndLetterCaseDoNotMatter() {
        openSearch()

        assertFinds("MATEMATİK") { it.subject == Subject.MATH }
        assertFinds("matematık") { it.subject == Subject.MATH }
        assertFinds("ÜÇGENLER") { it.topic == "Üçgenler" }
        assertFinds("inkilap") { it.subject == Subject.HISTORY }
        assertFinds("İNKILAP") { it.subject == Subject.HISTORY }
    }
}
