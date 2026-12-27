package com.yanlisdefteri.app.e2e

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.samples.SampleEntry
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.app.testing.seed.Seeded
import com.yanlisdefteri.app.ui.notebook.formatDay
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.report.WeeklyReports
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.YearMonth

private val dateChips = listOf("Bu hafta", "Bu ay", "Hepsi")

@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions")
class FilterE2eTest : AppE2eTest() {
    private fun openFilter() {
        launchNotebook()
        tap("Süz")
        shown(showButton(app.entries))
    }

    private fun showButton(matching: List<SampleEntry>): String {
        assertTrue("Süzgece uyan örnek olmalı", matching.isNotEmpty())
        return "${matching.size} soruyu göster"
    }

    // "Hepsi" hem tarih çipinde hem konu, kitap ve test satırlarında yazar.
    private fun chip(text: String) = compose.onNode(hasText(text) and isSelectable())

    private fun assertOnlyDateChip(selected: String) {
        chip(selected).assertIsSelected()
        (dateChips - selected).forEach { chip(it).assertIsNotSelected() }
    }

    @Test
    @Covers("SUZ-01")
    fun backLeavesTheFilterUnchanged() {
        openFilter()
        scrollClick("Fen")

        tap("Geri")

        assertListed(app.entries)
    }

    @Test
    @Covers("SUZ-02")
    fun clearRemovesEverySelection() {
        openFilter()
        scrollClick("Matematik")
        scrollClick("İşlem hatası")
        waitGone(showButton(app.entries))

        click("Temizle")

        shown(showButton(app.entries))
        chip("Matematik").assertIsNotSelected()
        chip("İşlem hatası").assertIsNotSelected()
    }

    @Test
    @Covers("SUZ-03")
    fun subjectChoiceUpdatesTheCountOnTheButton() {
        openFilter()

        scrollClick("Matematik")

        shown(showButton(app.entries.filter { it.subject == Subject.MATH }))
        chip("Matematik").assertIsSelected()
    }

    @Test
    @Covers("SUZ-04", "SEC-01", "SEC-02")
    fun topicSheetSelectionShowsOnTheRow() {
        openFilter()
        val entry = app.entries.first()

        click("Konu")
        click(name(entry))
        compose.onNode(hasText(name(entry)) and androidx.compose.ui.test.isToggleable()).assertIsOn()
        click("Tamam")

        waitGone("Tamam")
        shown(name(entry))
        shown(showButton(listOf(entry)))
    }

    @Test
    @Covers("SUZ-05", "SEC-01")
    fun bookSheetSelectionShowsOnTheRow() {
        openFilter()
        val book = app.entries.first().book

        click("Kitap")
        click(book)

        shown(book)
        shown(showButton(app.entries.filter { it.book == book }))
        click("Kitap")
        compose.onNode(hasText(book) and isSelectable()).assertIsSelected()
    }

    @Test
    @Covers("SUZ-06", "SEC-01")
    fun testSheetSelectionShowsOnTheRow() {
        openFilter()

        click("Test")
        click("Test 2")

        shown("Test 2")
        shown(showButton(app.entries.filter { it.test == 2 }))
        click("Test")
        compose.onNode(hasText("Test 2") and isSelectable()).assertIsSelected()
    }

    @Test
    @Seeded(Seed.FULL)
    @Covers("SUZ-07")
    fun oneDateRangeStaysSelected() {
        openFilter()
        val week = app.entries.filter { WeeklyReports.weekStart(it.addedOn) == WeeklyReports.weekStart(app.today) }
        val month = app.entries.filter { YearMonth.from(it.addedOn) == YearMonth.from(app.today) }

        scrollClick("Bu hafta")
        shown(showButton(week))
        assertOnlyDateChip("Bu hafta")

        scrollClick("Bu ay")
        shown(showButton(month))
        assertOnlyDateChip("Bu ay")

        chip("Hepsi").performClick()
        shown(showButton(app.entries))
        assertOnlyDateChip("Hepsi")
    }

    private fun pickToday() {
        openFilter()
        scrollClick("Tarih seç")
        shown("Eklenme tarihi")
        DatePickerDriver(compose).click(app.today)
    }

    private fun rangeText(): String {
        val day = formatDay(app.today, app.today)
        return "$day ile $day arası"
    }

    @Test
    @Covers("SUZ-08", "TAR-01")
    fun pickedRangeIsAppliedAndTheDialogCloses() {
        pickToday()

        click("Uygula")

        waitGone("Eklenme tarihi")
        shown(rangeText())
        shown(showButton(app.entries.filter { it.addedOn == app.today }))
    }

    @Test
    @Covers("TAR-02")
    fun cancellingTheDateDialogKeepsTheRange() {
        pickToday()

        click("Vazgeç")

        waitGone("Eklenme tarihi")
        absent(rangeText())
        shown(showButton(app.entries))
        chip("Hepsi").assertIsSelected()
    }

    @Test
    @Covers("SUZ-09")
    fun severalReasonsCanBeSelectedTogether() {
        openFilter()

        scrollClick("Dikkatsizlik")
        scrollClick("İşlem hatası")

        chip("Dikkatsizlik").assertIsSelected()
        chip("İşlem hatası").assertIsSelected()
        shown(showButton(app.entries.filter { it.reason == "Dikkatsizlik" || it.reason == "İşlem hatası" }))
    }

    @Test
    @Covers("SUZ-10")
    fun showButtonOpensTheNotebookWithExactlyTheMatchingQuestions() {
        openFilter()
        val math = app.entries.filter { it.subject == Subject.MATH }
        scrollClick("Matematik")

        click(showButton(math))

        assertListed(math)
    }

    @Test
    @Covers("SUZ-03")
    fun buttonIsDisabledWhenNothingMatches() {
        openFilter()

        scrollClick("Din Kültürü")

        shown("Uyan soru yok")
        compose.onNodeWithText("Uyan soru yok").assertIsNotEnabled()
    }
}
