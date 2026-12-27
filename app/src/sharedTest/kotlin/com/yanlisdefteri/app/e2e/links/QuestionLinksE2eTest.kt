package com.yanlisdefteri.app.e2e.links

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.e2e.AppE2eTest
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.samples.SampleEntry
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import com.yanlisdefteri.core.model.Subject
import org.junit.Test
import org.junit.runner.RunWith

/** Defterden, aramadan ve öğretmen listesinden soru bilgisine gidiş. */
@RunWith(AndroidJUnit4::class)
class QuestionLinksE2eTest : AppE2eTest() {
    // Açılan ekranın doğru soruya ait olduğu, konusu başka soruda geçmeyen örnekle anlaşılır.
    private fun single(samples: List<SampleEntry> = app.entries): SampleEntry =
        samples.first { sample -> app.entries.count { name(it) == name(sample) } == 1 }

    private fun openRow(entry: SampleEntry) {
        val row = hasText(name(entry)) and hasClickAction() and !hasSetTextAction()
        waitUntil { compose.onAllNodes(row).fetchSemanticsNodes().size == 1 }
        compose.onNode(row).performClick()
        compose.waitForIdle()
    }

    private fun assertInformationOf(entry: SampleEntry) {
        waitText("Soruyu sil")
        compose.onNodeWithText(name(entry)).assertExists()
    }

    @Test
    @Covers("DEF-06")
    fun notebookRowOpensQuestionInformation() {
        val entry = single()
        launchNotebook()
        click("Sık liste")

        revealText(name(entry))
        openRow(entry)

        assertInformationOf(entry)
    }

    @Test
    @Covers("ARA-03")
    fun searchResultOpensQuestionInformation() {
        val entry = single()
        launchNotebook()
        tap("Ara")
        waitDescription("Defterde ara")
        compose.onNode(hasSetTextAction()).performTextInput(name(entry))
        waitText("1 soru bulundu. Ders, konu, kitap, test ve hata nedeninde arar.")

        openRow(entry)

        assertInformationOf(entry)
    }

    @Test
    @Covers("OGR-02")
    fun teacherListRowOpensQuestionInformation() {
        val entry = single(app.entries.filter { it.askTeacher })
        launchNotebook()
        tap("Öğretmene sor listesi")
        waitText("2 soru bekliyor")

        openRow(entry)

        assertInformationOf(entry)
    }

    @Test
    fun wideCardsAreNamedAfterTheirQuestion() {
        launchNotebook()
        val subjects = Subject.entries.flatMap { listOf(it.displayName, it.shortName) }.toSet()
        ScreenAuditor(
            compose,
            listOf("Defter", "Ortak alt menü"),
            listOf("DEF-06"),
            mapOf("ders" to subjects, "soru" to app.entries.map(::name).toSet()),
            setOf("DEF-06"),
        ).audit()
    }
}
