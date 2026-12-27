package com.yanlisdefteri.app.e2e.review

import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.samples.SampleEntry
import com.yanlisdefteri.data.db.ExamState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

private const val SAVE = "Sonucu kaydet"

@RunWith(AndroidJUnit4::class)
class ExamMarkingE2eTest : ReviewE2eTest() {
    private fun openMarking() {
        launchHome()
        click("Süreli deneme")
        click("Denemeyi başlat")
        click("Bitir")
        click("Denemeyi bitir")
        waitText(SAVE)
    }

    private fun mark(description: String) = compose.onNodeWithContentDescription(description)

    private fun waitSelected(description: String) = waitUntil { runCatching { mark(description).assertIsSelected() }.isSuccess }

    private fun counter(marked: Int) = waitText("Kâğıdına bak, her soruyu işaretle. $marked / 3 işaretlendi.")

    /** Denemedeki sıraya göre örnek sorular. */
    private fun examOrder(): List<SampleEntry> {
        val byId = app.entries.associateBy { app.ids.getValue(it.id) }
        return checkNotNull(activeExam()).ordered.map { byId.getValue(it.questionId) }
    }

    @Test
    @Covers("ISR-01", "ISR-02")
    fun marksUpdateTheCounterAndReplaceEachOther() {
        openMarking()
        counter(0)

        tap("1. soru çözemedim")
        counter(1)
        waitSelected("1. soru çözemedim")
        mark("1. soru çözdüm").assertIsNotSelected()

        tap("1. soru çözdüm")
        waitUntil { activeExam()?.ordered?.first()?.solved == true }
        counter(1)
        waitSelected("1. soru çözdüm")
        mark("1. soru çözemedim").assertIsNotSelected()

        tap("1. soru çözemedim")
        waitUntil { activeExam()?.ordered?.first()?.solved == false }
        waitSelected("1. soru çözemedim")
        mark("1. soru çözdüm").assertIsNotSelected()
        counter(1)
    }

    @Test
    @Covers("ISR-03")
    fun savingSaysWhatIsMissingAndThenWritesScheduleAndMap() {
        load(dueSamples(2, 0, 0))
        openMarking()
        val (first, second, third) = examOrder()
        tap("1. soru çözdüm")
        counter(1)

        click(SAVE)
        shown("2 soru işaretlenmedi.")
        assertEquals(ExamState.MARKING, activeExam()?.exam?.state)

        tap("2. soru çözemedim")
        tap("3. soru çözdüm")
        counter(3)
        val before = allStored()
        click(SAVE)

        waitText("Kitaplar")
        waitUntil { activeExam() == null }
        bottomTab("Konular").assertIsSelected()
        assertSaved(first, before.getValue(first.id).streak, solved = true)
        assertSaved(second, before.getValue(second.id).streak, solved = false)
        assertSaved(third, before.getValue(third.id).streak, solved = true)
        waitText(name(second))
    }

    private fun assertSaved(
        entry: SampleEntry,
        streakBefore: Int,
        solved: Boolean,
    ) {
        // Örneklerin serisi 2 ya da 0'dır; çözülünce 14 ya da 3 gün, çözülemeyince 1 gün.
        when {
            !solved -> assertState(entry, streak = 0, dueInDays = 1, learned = false)
            streakBefore == 2 -> assertState(entry, streak = 3, dueInDays = 14, learned = true)
            else -> assertState(entry, streak = 1, dueInDays = 3, learned = false)
        }
    }

    @Test
    @Covers("ISR-04", "ISR-05")
    fun backAsksAndOnlyQuittingDropsTheMarks() {
        val before = allStored()
        val answered = events()
        openMarking()
        tap("1. soru çözdüm")
        counter(1)

        systemBack()
        shown("Denemeden çıkılsın mı?")
        click("Devam et")
        waitGone("Denemeden çıkılsın mı?")
        counter(1)
        mark("1. soru çözdüm").assertIsSelected()

        systemBack()
        click("Kaydetmeden çık")

        waitText("Denemeyi başlat")
        assertNull(activeExam())
        assertEquals(before, allStored())
        assertEquals(answered, events())
    }
}
