package com.yanlisdefteri.app.e2e

import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.core.model.Subject
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions")
class NotebookE2eTest : AppE2eTest() {
    private fun math() = app.entries.filter { it.subject == Subject.MATH }

    private fun checkbox(index: Int) = compose.onNodeWithContentDescription("${name(app.entries[index])} seç")

    @Test
    @Covers("DEF-01")
    fun searchButtonOpensSearchWithTheFieldFocused() {
        launchNotebook()

        tap("Ara")

        waitDescription("Defterde ara")
        compose.onNodeWithContentDescription("Defterde ara").assertIsFocused()
    }

    @Test
    @Covers("DEF-02")
    fun filterButtonOpensFiltering() {
        launchNotebook()

        tap("Süz")

        shown("6 soruyu göster")
        shown("Hata nedeni")
    }

    @Test
    @Covers("DEF-03")
    fun teacherButtonOpensTheTeacherList() {
        launchNotebook()

        tap("Öğretmene sor listesi")

        shown("${app.entries.count { it.askTeacher }} soru bekliyor")
    }

    @Test
    @Covers("DEF-04", "DEF-05")
    fun subjectChipsShowExactlyTheirQuestions() {
        launchNotebook()
        val math = math()

        click("Matematik ${math.size}")
        assertListed(math)
        compose.onNodeWithText("Matematik ${math.size}").assertIsSelected()

        click("Tümü")
        assertListed(app.entries)
        compose.onNodeWithText("Tümü").assertIsSelected()
    }

    @Test
    @Covers("DEF-07")
    fun selectingShowsTheCountBarUntilTheLastOneIsRemoved() {
        launchNotebook()
        val (first, second) = app.entries

        select(first)
        shown("1 soru seçili")
        compose.onNodeWithContentDescription("${name(first)} seç").assertIsOn()
        select(second)
        shown("2 soru seçili")

        select(first)
        shown("1 soru seçili")
        select(second)
        waitGone("1 soru seçili")
        absent("Etiketle")
    }

    private fun selectTwo() {
        launchNotebook()
        click("Sık liste")
        select(app.entries[0])
        select(app.entries[1])
        shown("2 soru seçili")
    }

    @Test
    @Covers("DEF-09")
    fun makePaperOpensPreparationWithTheSelection() {
        selectTwo()

        click("A4 yap")

        shown("Önizle")
        waitGone("A4 yap")
        shown("2 soru seçili")
        app.entries.take(2).forEach { waitDescription("${name(it)}, çıkar") }
        app.entries.drop(2).forEach { compose.onNodeWithContentDescription("${name(it)}, çıkar").assertDoesNotExist() }
    }

    @Test
    @Covers("DEF-10")
    fun clearingTheFilterBringsEveryQuestionBack() {
        launchNotebook()
        click("Matematik ${math().size}")
        assertListed(math())

        revealText("Süzmeyi temizle")
        click("Süzmeyi temizle")

        assertListed(app.entries)
    }

    @Test
    @Covers("DEF-11", "DEF-12")
    fun viewSwitchChangesBetweenWideCardsAndCompactRows() {
        launchNotebook()

        click("Sık liste")
        compose.onNodeWithText("Sık liste").assertIsSelected()
        compose.onNodeWithContentDescription("Soru görseli").assertDoesNotExist()
        assertListed(app.entries)

        revealText("Geniş")
        click("Geniş")
        compose.onNodeWithText("Geniş").assertIsSelected()
        compose.onNodeWithText("Sık liste").assertIsNotSelected()
        waitImages()
        compose.onAllNodesWithContentDescription("Soru görseli").onFirst().assertWidthIsAtLeast(300.dp)
    }

    @Test
    @Covers("DEF-13")
    fun closingTheSelectionBarClearsTheSelection() {
        selectTwo()

        tap("Kapat")

        waitGone("2 soru seçili")
        absent("A4 yap")
        checkbox(0).assertIsOff()
        checkbox(1).assertIsOff()
    }

    @Test
    @Covers("DEF-14")
    fun selectAllSelectsOnlyTheVisibleQuestions() {
        launchNotebook()
        click("Matematik ${math().size}")
        // Süzme arka planda hesaplanır; liste yerleşmeden dokunuş kayan satıra gider.
        assertListed(math())
        waitImages()
        select(math().first())

        revealText("Tümünü seç")
        click("Tümünü seç")

        shown("${math().size} soru seçili")
        revealText("Süzmeyi temizle")
        click("Süzmeyi temizle")
        waitText("${app.entries.size} soru")
        click("Sık liste")
        app.entries.forEach {
            reveal("${name(it)} seç")
            val box = compose.onNodeWithContentDescription("${name(it)} seç")
            if (it.subject == Subject.MATH) box.assertIsOn() else box.assertIsOff()
        }
    }

    @Test
    @Covers("DEF-15")
    fun retryReadsTheNotebookAgainAfterAReadError() {
        // Konu listesi ayarlardan okunur; bozuk ayar dosyası gerçek bir okuma hatasıdır.
        val context = ApplicationProvider.getApplicationContext<YanlisDefteriApplication>()
        val settings = File(context.filesDir, "datastore/settings.preferences_pb")
        settings.parentFile?.mkdirs()
        settings.writeBytes(byteArrayOf(-1, -1, -1, -1))
        launch()
        tab("Defter")
        shown("Sorular açılamadı")

        check(settings.delete())
        click("Tekrar dene")

        shown("6 soru")
        waitImages()
    }
}
