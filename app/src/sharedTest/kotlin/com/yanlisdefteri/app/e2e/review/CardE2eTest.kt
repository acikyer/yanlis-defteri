package com.yanlisdefteri.app.e2e.review

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.samples.SampleEntry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

private const val QUESTION = "Soru görseli"
private const val SOLUTION = "Çözüm görseli"
private const val SOLUTION_BUTTON = "Çözüm fotoğrafı"

@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions")
class CardE2eTest : ReviewE2eTest() {
    private fun waitCard(
        entry: SampleEntry,
        position: Int,
        total: Int,
    ) {
        waitText("$position / $total")
        shown(name(entry))
    }

    private fun twoCards(): List<SampleEntry> = load(dueSamples(1, 1))

    @Test
    @Covers("KAR-01")
    fun closeReturnsHomeAndKeepsTheMarks() {
        val (first, second) = twoCards()
        openCards()
        waitCard(first, 1, 2)
        click("Çözdüm")
        waitCard(second, 2, 2)

        tap("Kapat")

        shown("A4 hazırla")
        assertState(first, streak = 2, dueInDays = 7, learned = false)
        assertState(second, streak = 1, dueInDays = 0, learned = false)
    }

    @Test
    @Covers("KAR-02", "ARK-02")
    fun solutionButtonTurnsTheCardOnlyWhenThereIsAPhoto() {
        val (first, second) = twoCards()
        addSolution(first)
        openCards()
        waitCard(first, 1, 2)

        click(SOLUTION_BUTTON)
        waitDescription(SOLUTION)
        shown("Senin çözüm fotoğrafın")
        compose.waitForIdle()

        click("Soruya dön")
        waitDescription(QUESTION)
        absent("Senin çözüm fotoğrafın")
        shown(SOLUTION_BUTTON)

        click("Çözdüm")
        waitCard(second, 2, 2)
        absent(SOLUTION_BUTTON)
    }

    private fun assertFailedMovesOn(mark: () -> Unit) {
        val (first, second) = twoCards()
        openCards()
        waitCard(first, 1, 2)

        mark()

        waitCard(second, 2, 2)
        assertState(first, streak = 0, dueInDays = 1, learned = false)
        assertState(second, streak = 1, dueInDays = 0, learned = false)
        assertEquals(false, events().last().solved)
    }

    private fun assertSolvedMovesOn(mark: () -> Unit) {
        val (first, second) = twoCards()
        openCards()
        waitCard(first, 1, 2)

        mark()

        waitCard(second, 2, 2)
        assertState(first, streak = 2, dueInDays = 7, learned = false)
        assertEquals(true, events().last().solved)
    }

    @Test
    @Covers("KAR-03")
    fun failedButtonBringsTheQuestionBackTomorrow() = assertFailedMovesOn { click("Çözemedim") }

    @Test
    @Covers("KAR-03")
    fun swipingLeftDoesTheSameAsFailed() = assertFailedMovesOn { swipe(solved = false) }

    @Test
    @Covers("KAR-04")
    fun solvedButtonMovesTheQuestionToTheNextInterval() = assertSolvedMovesOn { click("Çözdüm") }

    @Test
    @Covers("KAR-04")
    fun swipingRightDoesTheSameAsSolved() = assertSolvedMovesOn { swipe(solved = true) }

    @Test
    @Covers("KAR-05")
    fun continueBringsNewCardsWhileReviewsAreWaiting() {
        val (first, second) = twoCards()
        dailyGoal(1)
        openCards()
        waitCard(first, 1, 1)
        click("Çözdüm")
        shown("Bugünkü hedef tamam")

        click("Devam et")

        waitCard(second, 1, 1)
    }

    @Test
    @Covers("KAR-06")
    fun homeButtonAfterTheSessionOpensHome() {
        val entry = load(dueSamples(1)).single()
        openCards()
        waitCard(entry, 1, 1)
        click("Çözdüm")
        shown("Çözdüğün: 1, çözemediğin: 0")
        absent("Devam et")

        click("Ana ekrana dön")

        shown("A4 hazırla")
    }

    @Test
    @Covers("KAR-06")
    fun homeButtonWithNothingDueOpensHome() {
        load(emptyList())
        openCardsFromNotification()
        shown("Bugün tekrar yok")
        shown("Sırası gelen soru olunca burada görünür.")

        click("Ana ekrana dön")

        waitText("İlk yanlışını ekle")
    }

    @Test
    @Covers("KAR-07")
    fun retryReadsAgainAfterAReadError() {
        val due = runBlocking { app.data.reviews.observeDue(app.today).first() }
        // Ayar dosyası henüz okunmadan bozulur; bozuk dosya gerçek bir okuma hatasıdır.
        val settings = breakSettings()
        openCardsFromNotification()
        waitText("Tekrar açılamadı")

        check(settings.delete())
        click("Yeniden dene")

        waitText("1 / ${due.size}")
        shown(topicName(checkNotNull(due.first().topicId)))
    }

    private fun turnToBack(): List<SampleEntry> {
        val samples = twoCards()
        addSolution(samples.first())
        openCards()
        waitCard(samples.first(), 1, 2)
        click(SOLUTION_BUTTON)
        waitDescription(SOLUTION)
        return samples
    }

    @Test
    @Covers("ARK-01")
    fun closeOnTheBackReturnsHome() {
        val (first) = turnToBack()

        tap("Kapat")

        shown("A4 hazırla")
        assertState(first, streak = 1, dueInDays = -1, learned = false)
    }

    @Test
    @Covers("ARK-03")
    fun failedOnTheBackHasTheSameResultAsOnTheFront() {
        val (first, second) = turnToBack()

        click("Çözemedim")

        waitCard(second, 2, 2)
        waitDescription(QUESTION)
        assertState(first, streak = 0, dueInDays = 1, learned = false)
    }

    @Test
    @Covers("ARK-04")
    fun solvedOnTheBackHasTheSameResultAsOnTheFront() {
        val (first, second) = turnToBack()

        click("Çözdüm")

        waitCard(second, 2, 2)
        waitDescription(QUESTION)
        assertState(first, streak = 2, dueInDays = 7, learned = false)
    }

    @Test
    @Covers("AKIS-20")
    fun solvingAndFailingFollowTheIntervals() {
        val samples = load(dueSamples(null, 0, 1, 2, 3, 2))
        val (fresh, zero, one) = samples
        val two = samples[3]
        val three = samples[4]
        val failed = samples.last()
        // Hiç yanıtlanmamış yeni soru, eklendiğinin ertesi günü sıradadır (1 gün).
        assertState(fresh, streak = 0, dueInDays = 0, learned = false)
        openCards()

        listOf(zero, one, two, three, failed, fresh).forEach { expected ->
            waitUntil { compose.hasText(name(expected)) }
            click(if (expected == failed) "Çözemedim" else "Çözdüm")
        }

        shown("Çözdüğün: 5, çözemediğin: 1")
        assertState(fresh, streak = 1, dueInDays = 3, learned = false)
        assertState(zero, streak = 1, dueInDays = 3, learned = false)
        assertState(one, streak = 2, dueInDays = 7, learned = false)
        assertState(two, streak = 3, dueInDays = 14, learned = true)
        assertState(three, streak = 4, dueInDays = 30, learned = true)
        assertState(failed, streak = 0, dueInDays = 1, learned = false)
    }
}
