package com.yanlisdefteri.app.exam

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ExamScenario
import com.yanlisdefteri.app.testing.MainThread
import com.yanlisdefteri.app.testing.await
import com.yanlisdefteri.app.testing.flakySource
import com.yanlisdefteri.data.db.ExamState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val SEVERAL_TICKS_MS = 800L
private const val WAIT_MS = 10_000L

@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions")
class ExamViewModelTest {
    @get:Rule
    val main = MainThread()

    private val scenario = ExamScenario()
    private val source = flakySource(scenario.source, scenario.flaky)

    private fun model(saved: SavedStateHandle = SavedStateHandle()) = main.create { ExamViewModel(saved, source) }

    private inline fun <reified T : ExamUiState> ExamViewModel.await(crossinline condition: (T) -> Boolean = { true }): T =
        state.await { it is T && condition(it) } as T

    private fun ExamViewModel.solving() = await<ExamUiState.Solving>()

    private fun markingModel(saved: SavedStateHandle = SavedStateHandle()): ExamViewModel {
        val model = model(saved)
        model.solving()
        main.run { model.finish() }
        model.await<ExamUiState.Marking>()
        return model
    }

    private fun ExamViewModel.markAll(solved: (Int) -> Boolean = { true }) {
        val questions = await<ExamUiState.Marking>().questions
        main.run { questions.forEachIndexed { index, question -> mark(question.questionId, solved(index)) } }
        await<ExamUiState.Marking> { it.unmarkedCount == 0 }
    }

    @Test
    fun positionSurvivesProcessDeathThroughSavedState() {
        scenario.start()
        val saved = SavedStateHandle()
        val first = model(saved)
        first.solving()

        main.run {
            first.select(2)
            first.select(7)
        }

        assertEquals(2, first.solving().position)
        assertEquals(2, model(saved).solving().position)
    }

    @Test
    fun clockDrivesCountdownAndTimeUpMovesToMarking() {
        scenario.start()
        val model = model()
        assertEquals(540, model.solving().remainingSeconds)
        scenario.passSeconds(100)
        model.await<ExamUiState.Solving> { it.remainingSeconds == 440L }

        scenario.passSeconds(-3600)
        model.await<ExamUiState.Solving> { it.remainingSeconds == 540L }
        scenario.passSeconds(3600 + 439)
        model.await<ExamUiState.Solving> { it.remainingSeconds == 1L }

        scenario.passSeconds(1)

        assertEquals(true, model.await<ExamUiState.Marking>().timeUp)
        assertEquals(ExamState.MARKING, scenario.active()?.exam?.state)
    }

    @Test
    fun wallClockChangesDoNotMoveTheTimerWithinOneBoot() {
        scenario.countBoot()
        scenario.start()
        val model = model()
        model.solving()
        scenario.passBootMillis(100_000)
        model.await<ExamUiState.Solving> { it.remainingSeconds == 440L }

        for (jump in listOf(3600L, -7200L)) {
            scenario.passSeconds(jump)
            Thread.sleep(SEVERAL_TICKS_MS)
            assertEquals(440, model.solving().remainingSeconds)
            assertEquals(ExamState.RUNNING, scenario.active()?.exam?.state)
        }
        // Yarım saniye kala hâlâ 00:01 görünür.
        scenario.passBootMillis(439_500)
        model.await<ExamUiState.Solving> { it.remainingSeconds == 1L }
        scenario.passBootMillis(500)

        assertEquals(true, model.await<ExamUiState.Marking>().timeUp)
    }

    @Test
    fun earlyFinishIsNotCalledTimeUpWhenTheWallClockIsAhead() {
        scenario.countBoot()
        scenario.start()
        val model = model()
        model.solving()
        scenario.passSeconds(3600)

        main.run { model.finish() }

        assertEquals(false, model.await<ExamUiState.Marking>().timeUp)
        assertEquals(false, model().await<ExamUiState.Marking>().timeUp)
    }

    @Test
    fun countdownKeepsRunningAfterAFailedQuit() {
        scenario.start()
        val model = model()
        model.solving()
        val gate = CompletableDeferred<Unit>()
        scenario.flaky.stopGate = gate
        scenario.flaky.stopBroken = true

        main.run { model.quit() }
        // Sayaç çıkış sürerken durur; hata sonrası yeniden başlamalı.
        Thread.sleep(SEVERAL_TICKS_MS)
        gate.complete(Unit)
        model.await<ExamUiState.Solving> { it.error == ExamError.STORE }
        scenario.passSeconds(100)

        model.await<ExamUiState.Solving> { it.remainingSeconds == 440L }
    }

    @Test
    fun earlyFinishStaysEarlyAfterTheEndTimePasses() {
        scenario.start()
        val saved = SavedStateHandle()
        assertEquals(false, markingModel(saved).await<ExamUiState.Marking>().timeUp)

        scenario.passSeconds(3600)

        assertEquals(false, model(saved).await<ExamUiState.Marking>().timeUp)
        assertEquals(true, model().await<ExamUiState.Marking>().timeUp)
    }

    @Test
    fun unmarkedQuestionsBlockSaving() {
        scenario.start()
        val model = markingModel()
        val second = model.await<ExamUiState.Marking>().questions[1].questionId

        main.run {
            model.mark(second, true)
            model.save()
        }
        val blocked = model.await<ExamUiState.Marking> { it.blockedAttempts == 1 && !it.saving }
        main.run { model.save() }
        model.await<ExamUiState.Marking> { it.blockedAttempts == 2 && !it.saving }

        assertEquals(2, blocked.unmarkedCount)
        assertEquals(0, blocked.firstUnmarkedIndex)
        assertEquals(0, scenario.flaky.finishCalls)
        assertEquals(0, scenario.reviewCount())
    }

    @Test
    fun savingChangesReviewDaysOnceEvenWithDoubleTap() {
        val exam = scenario.start()
        val ids = exam.ordered.map { it.questionId }
        val before = ids.map { scenario.question(it).nextDueDay }
        val model = markingModel()
        model.markAll { it != 1 }
        scenario.passSeconds(3 * 86_400L)
        val gate = CompletableDeferred<Unit>()
        scenario.flaky.finishGate = gate

        main.run {
            model.save()
            model.save()
            model.mark(ids.first(), false)
            model.quit()
        }
        model.await<ExamUiState.Marking> { it.saving }
        gate.complete(Unit)
        model.await<ExamUiState.Saved>()

        assertEquals(1, scenario.flaky.finishCalls)
        assertEquals(3, scenario.reviewCount())
        assertEquals(listOf(1, 0, 1), ids.map { scenario.question(it).streak })
        assertEquals(3, ids.map { scenario.question(it).nextDueDay }.zip(before).count { it.first != it.second })
        assertEquals(ExamState.DONE, scenario.exam().exam.state)
        assertNull(scenario.active())
    }

    @Test
    fun failedSaveKeepsMarksAndCanBeRetried() {
        scenario.start()
        val model = markingModel()
        model.markAll()
        scenario.flaky.finishBroken = true

        main.run { model.save() }
        val failed = model.await<ExamUiState.Marking> { it.error == ExamError.SAVE && !it.saving }

        assertEquals(3, failed.marks.size)
        assertEquals(0, scenario.reviewCount())
        scenario.flaky.finishBroken = false
        main.run { model.save() }
        model.await<ExamUiState.Saved>()
        assertEquals(3, scenario.reviewCount())
    }

    @Test
    fun quitRemovesMarksBeforeClosingSoNothingIsRecorded() {
        val exam = scenario.start()
        val ids = exam.ordered.map { it.questionId }
        val before = ids.map { scenario.question(it) }
        val model = markingModel()
        model.markAll()

        main.run { model.quit() }
        model.await<ExamUiState.Closed>()

        assertEquals(0, scenario.reviewCount())
        assertEquals(before, ids.map { scenario.question(it) })
        assertEquals(ExamState.DONE, scenario.exam().exam.state)
        assertNull(scenario.active())
    }

    @Test
    fun quitWhileSolvingClosesWithoutRecording() {
        scenario.start()
        val model = model()
        model.solving()

        main.run { model.quit() }
        model.await<ExamUiState.Closed>()

        assertNull(scenario.active())
        assertEquals(0, scenario.reviewCount())
    }

    @Test
    fun quitWaitsForAMarkStillBeingWritten() {
        scenario.start()
        val model = markingModel()
        val question =
            model
                .await<ExamUiState.Marking>()
                .questions
                .first()
                .questionId
        val gate = CompletableDeferred<Unit>()
        scenario.flaky.markGate = gate

        main.run {
            model.mark(question, true)
            model.quit()
        }
        runBlocking { withTimeout(WAIT_MS) { while (scenario.flaky.markCalls == 0) delay(10) } }
        scenario.flaky.markGate = null
        gate.complete(Unit)
        model.await<ExamUiState.Closed>()

        assertEquals(0, scenario.reviewCount())
    }

    @Test
    fun interruptedQuitNeverRecordsAndCanBeRepeated() {
        scenario.start()
        val model = markingModel()
        model.markAll()
        scenario.flaky.unmarkBroken = true

        main.run { model.quit() }
        model.await<ExamUiState.Marking> { it.error == ExamError.STORE }

        assertEquals(0, scenario.flaky.finishCalls)
        assertEquals(0, scenario.reviewCount())
        assertNotNull(scenario.active())
        scenario.flaky.unmarkBroken = false
        main.run { model.quit() }
        model.await<ExamUiState.Closed>()
        assertEquals(0, scenario.reviewCount())
    }

    @Test
    fun deletedQuestionLeavesAGapButRealPositionIsMarked() {
        val exam = scenario.start()
        val ids = exam.ordered.map { it.questionId }
        scenario.delete(ids[1])
        val model = markingModel()

        assertEquals(listOf(ids[0], ids[2]), model.await<ExamUiState.Marking>().questions.map { it.questionId })
        main.run { model.mark(ids[2], false) }
        model.await<ExamUiState.Marking> { it.marks == mapOf(ids[2] to false) }

        assertEquals(listOf(0 to null, 2 to false), scenario.exam().ordered.map { it.position to it.solved })
    }

    @Test
    fun deletingQuestionsDuringTheExamDropsThemAndTheLastOneClosesIt() {
        val ids = scenario.start().ordered.map { it.questionId }
        val model = model()
        model.solving()
        main.run { model.select(2) }

        scenario.delete(ids[0])
        val left = model.await<ExamUiState.Solving> { it.questions.size == 2 }
        assertEquals(1, left.position)

        scenario.delete(ids[1], ids[2])
        model.await<ExamUiState.AllDeleted>()
        assertNull(scenario.active())
    }

    @Test
    fun finishedExamIsReportedAfterProcessDeath() {
        scenario.start()
        val saved = SavedStateHandle()
        val model = markingModel(saved)
        model.markAll()
        main.run { model.save() }
        model.await<ExamUiState.Saved>()

        model(saved).await<ExamUiState.Saved>()

        assertEquals(3, scenario.reviewCount())
    }

    @Test
    fun noExamClosesAndReadFailureCanBeRetried() {
        model().await<ExamUiState.Closed>()

        scenario.start()
        scenario.flaky.observeBroken = true
        val model = model()
        model.await<ExamUiState.LoadFailed>()

        scenario.flaky.observeBroken = false
        main.run { model.load() }
        assertEquals(3, model.solving().questions.size)
    }
}
