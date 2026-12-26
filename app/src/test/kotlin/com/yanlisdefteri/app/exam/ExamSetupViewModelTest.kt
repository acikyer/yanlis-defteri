package com.yanlisdefteri.app.exam

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ExamScenario
import com.yanlisdefteri.app.testing.MainThread
import com.yanlisdefteri.app.testing.await
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.question.AiTags
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExamSetupViewModelTest {
    @get:Rule
    val main = MainThread()

    private val scenario = ExamScenario()
    private val saved = SavedStateHandle()

    private fun seed() {
        scenario.questions(4)
        scenario.questions(12, AiTags(Subject.SCIENCE))
    }

    private fun model() = main.create { ExamSetupViewModel(saved, scenario.flaky) }

    private fun ExamSetupViewModel.await(condition: (ExamSetupState) -> Boolean) = state.await(condition)

    private fun ready() = model().also { model -> model.await { !it.loading } }

    @Test
    fun startsOnFullestSubjectWithDefaults() {
        seed()

        val state = ready().state.value

        assertEquals(Subject.SCIENCE, state.subject)
        assertEquals(Triple(12, 10, 30), Triple(state.available, state.count, state.minutes))
    }

    @Test
    fun minutesFollowCountUntilChangedByHand() {
        seed()
        val model = ready()

        main.run { model.setCount(5) }
        assertEquals(15, model.state.value.minutes)
        main.run {
            model.setMinutes(40)
            model.setCount(8)
        }
        assertEquals(40, model.state.value.minutes)
        main.run { model.selectSubject(Subject.MATH) }
        assertEquals(Triple(4, 4, 40), model.state.value.let { Triple(it.available, it.count, it.minutes) })
    }

    @Test
    fun choicesSurviveProcessDeathThroughSavedState() {
        seed()
        val model = ready()
        main.run {
            model.selectSubject(Subject.MATH)
            model.setCount(2)
            model.setMinutes(500)
        }

        val restored = ready().state.value

        assertEquals(Triple(Subject.MATH, 2, 180), Triple(restored.subject, restored.count, restored.minutes))
    }

    @Test
    fun emptySubjectCannotStart() {
        seed()
        val model = ready()

        main.run {
            model.selectSubject(Subject.TURKISH)
            model.start()
        }

        assertEquals(0, model.state.value.count)
        assertFalse(model.state.value.canStart)
        assertEquals(0, scenario.flaky.startCalls)
    }

    @Test
    fun doubleTapCreatesOneExamWithChosenTime() {
        seed()
        val model = ready()
        val gate = CompletableDeferred<Unit>()
        scenario.flaky.startGate = gate

        main.run {
            model.start()
            model.start()
        }
        gate.complete(Unit)
        model.await { it.openExam }

        val exam = checkNotNull(scenario.active())
        assertEquals(1, scenario.flaky.startCalls)
        assertEquals(Subject.SCIENCE, exam.exam.subject)
        assertEquals(10, exam.items.size)
        assertEquals(30 * 60L, exam.exam.durationSeconds)
    }

    @Test
    fun missingQuestionsAreReported() {
        seed()
        scenario.flaky.startEmpty = true
        val model = ready()

        main.run { model.start() }
        model.await { it.error == SetupError.NO_QUESTIONS }

        assertFalse(model.state.value.openExam)
        assertNull(scenario.active())
    }

    @Test
    fun pendingExamIsOpenedOnEnter() {
        val model = model()
        main.run { model.enter() }
        assertFalse(model.state.value.openExam)

        scenario.start()
        main.run { model.enter() }
        model.await { it.openExam }

        main.run { model.examOpened() }
        assertFalse(model.state.value.openExam)
    }

    @Test
    fun failuresAreShownAndRetryRecovers() {
        seed()
        scenario.flaky.countsBroken = true
        val model = model()
        model.await { it.error == SetupError.LOAD }
        main.run { model.selectSubject(Subject.SCIENCE) }
        assertEquals(SetupError.LOAD, model.state.value.error)

        scenario.flaky.countsBroken = false
        main.run { model.retry() }
        model.await { it.error == null && it.available == 12 }

        scenario.flaky.startBroken = true
        main.run { model.start() }
        model.await { it.error == SetupError.START }
        assertTrue(model.state.value.canStart)
    }

    @Test
    fun unreadableExamBlocksStartUntilReadSucceeds() {
        seed()
        scenario.flaky.activeBroken = true
        val model = model()

        main.run { model.enter() }
        model.await { it.error == SetupError.LOAD && it.available == 12 }
        assertFalse(model.state.value.canStart)
        main.run { model.setCount(2) }
        assertEquals(SetupError.LOAD, model.state.value.error)

        scenario.flaky.activeBroken = false
        main.run { model.retry() }
        model.await { it.canStart && it.error == null }
    }
}
