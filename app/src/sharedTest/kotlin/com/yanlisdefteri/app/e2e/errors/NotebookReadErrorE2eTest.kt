package com.yanlisdefteri.app.e2e.errors // kural-muaf(KT_EMPTY_TEST): doğrulama AppE2eTest beklemelerindedir

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.e2e.AppE2eTest
import com.yanlisdefteri.app.testing.Covers
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

private const val ERROR = "Sorular açılamadı"

/** Alt ekranlar yalnız sağlam defterden açılabildiği için okuma, ekran açıkken bozulur. */
@RunWith(AndroidJUnit4::class)
class NotebookReadErrorE2eTest : AppE2eTest() {
    private fun failWhileOpen(): () -> Unit {
        val (broken, written) = app.entries.filterNot { it.askTeacher }
        val repair = breakQuestionRow(app.ids.getValue(broken.id))
        // Uygulamanın kendi yazması açık sorguları yeniden koşturur.
        runBlocking { app.data.questions.setAskTeacher(app.ids.getValue(written.id), true) }
        waitText(ERROR)
        return repair
    }

    private fun retry(repair: () -> Unit) {
        repair()
        click("Tekrar dene")
        waitGone(ERROR)
    }

    @Test
    @Covers("OGR-06")
    fun teacherListRetryReadsTheListAgain() {
        launchNotebook()
        tap("Öğretmene sor listesi")
        waitText("2 soru bekliyor")

        val repair = failWhileOpen()
        absent("2 soru bekliyor")
        retry(repair)

        waitText("3 soru bekliyor")
    }

    @Test
    @Covers("SUZ-11")
    fun filterRetryShowsTheFilterAgain() {
        launchNotebook()
        tap("Süz")
        waitText("6 soruyu göster")

        val repair = failWhileOpen()
        absent("6 soruyu göster")
        retry(repair)

        waitText("6 soruyu göster")
    }

    @Test
    @Covers("ARA-04")
    fun searchRetryBringsBackAWorkingSearch() {
        launchNotebook()
        tap("Ara")
        waitUntil { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }

        val repair = failWhileOpen()
        retry(repair)

        waitUntil { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasSetTextAction()).performTextInput("fen bil")
        waitText("1 soru bulundu. Ders, konu, kitap, test ve hata nedeninde arar.")
    }

    @Test
    @Covers("TOP-10")
    fun bulkTagRetryShowsTheSelectionAgain() {
        launchNotebook()
        click("Sık liste")
        select(app.entries[0])
        select(app.entries[1])
        click("Etiketle")
        waitText("2 soruyu etiketle")

        val repair = failWhileOpen()
        absent("2 soruyu etiketle")
        retry(repair)

        waitText("2 soruyu etiketle")
        waitText("2 soruya uygula")
    }
}
