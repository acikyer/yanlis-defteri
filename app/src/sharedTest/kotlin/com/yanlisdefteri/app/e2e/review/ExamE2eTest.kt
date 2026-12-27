package com.yanlisdefteri.app.e2e.review

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.ExamState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

private const val DECREASE = "Azalt"
private const val INCREASE = "Artır"
private const val COUNT = 0
private const val MINUTES = 1
private const val START = "Denemeyi başlat"
private const val MILLIS_PER_MINUTE = 60_000L

@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions")
class ExamE2eTest : ReviewE2eTest() {
    private fun openSetup() {
        launchHome()
        click("Süreli deneme")
        waitText("Defterde 3 var")
    }

    private fun start() {
        openSetup()
        click(START)
        waitText("Bitir")
        waitText("Soru 1")
    }

    private fun stepper(
        description: String,
        index: Int,
    ) = compose.onAllNodesWithContentDescription(description)[index]

    private fun press(
        description: String,
        index: Int,
    ) {
        stepper(description, index).performClick()
        compose.waitForIdle()
    }

    @Test
    @Covers("DEK-01")
    fun backReturnsHome() {
        openSetup()

        tap("Geri")

        shown("A4 hazırla")
        assertNull(activeExam())
    }

    @Test
    @Covers("DEK-02")
    fun choosingASubjectUpdatesTheAvailableCount() {
        openSetup()

        click(Subject.SCIENCE.shortName)

        compose.onNodeWithText(Subject.SCIENCE.shortName).assertIsSelected()
        shown("Defterde 1 var")
        click(Subject.ENGLISH.shortName)
        shown("Defterde 0 var")
    }

    @Test
    @Covers("DEK-03")
    fun decreaseLowersCountAndTimeAndStopsAtTheMinimum() {
        openSetup()
        shown("9 dk")

        press(DECREASE, MINUTES)
        shown("4 dk")
        press(DECREASE, MINUTES)
        shown("1 dk")
        stepper(DECREASE, MINUTES).assertIsNotEnabled()

        press(DECREASE, COUNT)
        shown("2")
        press(DECREASE, COUNT)
        shown("1")
        stepper(DECREASE, COUNT).assertIsNotEnabled()
    }

    @Test
    @Covers("DEK-04")
    fun increaseStopsAtTheNotebookCountAndAddsTime() {
        openSetup()
        stepper(INCREASE, COUNT).assertIsNotEnabled()
        press(DECREASE, COUNT)
        shown("2")
        stepper(INCREASE, COUNT).assertIsEnabled()

        press(INCREASE, COUNT)

        shown("3")
        stepper(INCREASE, COUNT).assertIsNotEnabled()
        press(INCREASE, MINUTES)
        shown("14 dk")
    }

    @Test
    @Covers("DEK-05")
    fun startBeginsWithTheChosenCountAndTime() {
        openSetup()
        press(DECREASE, COUNT)
        press(INCREASE, MINUTES)
        shown("11 dk")

        click(START)

        waitText("Bitir")
        val exam = checkNotNull(activeExam())
        assertEquals(2, exam.items.size)
        assertEquals(11 * 60L, exam.exam.durationSeconds)
        assertEquals(Subject.MATH, exam.exam.subject)
        waitDescription("2. soru")
        compose.onNodeWithContentDescription("3. soru").assertDoesNotExist()
        shown("kaldı, 11 dakikadan")
    }

    @Test
    @Covers("DEK-05")
    fun startIsDisabledForASubjectWithoutQuestions() {
        openSetup()

        click(Subject.ENGLISH.shortName)

        shown("Bu derste kayıtlı soru yok. Önce deftere soru ekle.")
        compose.onNodeWithText(START).assertIsNotEnabled()
        assertNull(activeExam())
    }

    private fun assertQuestion(number: Int) {
        waitText("Soru $number")
        waitDescription("$number. sorunun fotoğrafı")
        compose.onNodeWithContentDescription("$number. soru").assertIsSelected()
    }

    @Test
    @Covers("DEN-02", "DEN-03", "DEN-04")
    fun previousNextAndNumbersMoveBetweenQuestions() {
        start()
        assertQuestion(1)
        compose.onNodeWithText("Önceki").assertIsNotEnabled()

        click("Sonraki soru")
        assertQuestion(2)
        click("Sonraki soru")
        assertQuestion(3)
        compose.onNodeWithText("Sonraki soru").assertIsNotEnabled()

        click("Önceki")
        assertQuestion(2)
        tap("1. soru")
        assertQuestion(1)
        tap("3. soru")
        assertQuestion(3)
    }

    @Test
    @Covers("DEN-01", "DEN-05")
    fun finishAsksFirstAndThenOpensMarking() {
        start()

        click("Bitir")
        shown("Denemeyi bitir?")
        assertEquals(ExamState.RUNNING, activeExam()?.exam?.state)
        click("Denemeyi bitir")

        waitText("Sonucu kaydet")
        shown("Deneme bitti")
        waitUntil { activeExam()?.exam?.state == ExamState.MARKING }
    }

    @Test
    @Covers("DEN-06")
    fun continueClosesTheDialogAndTheTimeKeepsRunning() {
        start()
        click("Bitir")
        val before = remainingMillis()

        click("Devam et")

        waitGone("Denemeyi bitir?")
        passTime(2_000)
        assertEquals(ExamState.RUNNING, activeExam()?.exam?.state)
        assertTrue("Süre işlemeli", remainingMillis() <= before - 2_000)
        waitGone("09:00")
    }

    @Test
    @Covers("DEN-07")
    fun backAsksAndQuittingDeletesTheExam() {
        val before = allStored()
        val answered = events()
        start()

        systemBack()
        shown("Denemeden çıkılsın mı?")
        click("Kaydetmeden çık")

        waitText("Denemeyi başlat")
        systemBack()
        shown("A4 hazırla")
        assertNull(activeExam())
        assertEquals(before, allStored())
        assertEquals(answered, events())
    }

    @Test
    @Covers("AKIS-21")
    fun backgroundedExamRunsOutAndItsResultReachesTheMap() {
        val entry = load(dueSamples(2)).single()
        openApp()
        click("Süreli deneme")
        waitText("Defterde 1 var")
        press(DECREASE, MINUTES)
        shown("1 dk")
        click(START)
        waitText("Bitir")
        assertTrue(remainingMillis() in 1..MILLIS_PER_MINUTE)

        moveTo(Lifecycle.State.CREATED)
        passTime(MILLIS_PER_MINUTE + 1_000)
        moveTo(Lifecycle.State.RESUMED)

        waitText("Süre bitti")
        tap("1. soru çözdüm")
        click("Sonucu kaydet")
        waitText("Öğrenildi")
        waitUntil { activeExam() == null }
        assertState(entry, streak = 3, dueInDays = 14, learned = true)
        shown(name(entry))
        shown("Bu dersteki yanlışların hepsi öğrenildi.")
    }
}
