package com.yanlisdefteri.app.exam

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.FakeExamGateway
import com.yanlisdefteri.app.testing.TEST_NOW
import com.yanlisdefteri.app.testing.TestClock
import com.yanlisdefteri.app.testing.examQuestions
import com.yanlisdefteri.app.testing.testDirectory
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class ExamSetupViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val gateway =
        FakeExamGateway(mapOf(Subject.MATH to examQuestions(4), Subject.SCIENCE to examQuestions(21)))
    private val directory = testDirectory("kur")
    private val store = ExamStore(directory, dispatcher)
    private val saved = SavedStateHandle()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun model() = ExamSetupViewModel(saved, gateway, store, TestClock(), Random(3))

    @Test
    fun startsOnFullestSubjectWithDefaults() =
        runTest(dispatcher) {
            val state = model().state.value

            assertEquals(Subject.SCIENCE, state.subject)
            assertEquals(Triple(21, 10, 30), Triple(state.available, state.count, state.minutes))
        }

    @Test
    fun minutesFollowCountUntilChangedByHand() =
        runTest(dispatcher) {
            val model = model()

            model.setCount(5)
            assertEquals(15, model.state.value.minutes)
            model.setMinutes(40)
            model.setCount(8)
            assertEquals(40, model.state.value.minutes)
            model.selectSubject(Subject.MATH)
            assertEquals(Triple(4, 4, 40), model.state.value.let { Triple(it.available, it.count, it.minutes) })
        }

    @Test
    fun choicesSurviveProcessDeathThroughSavedState() =
        runTest(dispatcher) {
            model().apply {
                selectSubject(Subject.MATH)
                setCount(2)
                setMinutes(500)
            }

            val restored = model().state.value

            assertEquals(Triple(Subject.MATH, 2, 180), Triple(restored.subject, restored.count, restored.minutes))
        }

    @Test
    fun emptySubjectCannotStart() =
        runTest(dispatcher) {
            val model = model()

            model.selectSubject(Subject.TURKISH)
            model.start()

            assertEquals(0, model.state.value.count)
            assertFalse(model.state.value.canStart)
            assertEquals(0, gateway.candidateCalls)
        }

    @Test
    fun doubleTapCreatesOneExam() =
        runTest(dispatcher) {
            val model = model()
            val gate = CompletableDeferred<Unit>()
            gateway.candidatesGate = gate

            model.start()
            model.start()
            assertEquals(1, gateway.candidateCalls)
            gate.complete(Unit)
            val first = store.load()

            assertTrue(model.state.value.openExam)
            assertEquals(1, gateway.candidateCalls)
            assertEquals(10, first?.questionIds?.size)
            assertEquals(TEST_NOW, first?.startedAtMillis)
            assertEquals(30, first?.durationMinutes)
            assertEquals(Subject.SCIENCE, first?.subject)
            assertNotEquals("", first?.examId)
        }

    @Test
    fun questionsDeletedBeforeStartAreReported() =
        runTest(dispatcher) {
            val model = model()
            gateway.candidatesGone = true

            model.start()

            assertEquals(SetupError.NO_QUESTIONS, model.state.value.error)
            assertFalse(model.state.value.openExam)
            assertNull(store.load())
        }

    @Test
    fun pendingExamIsOpenedOnEnter() =
        runTest(dispatcher) {
            val model = model()
            model.enter()
            assertFalse(model.state.value.openExam)

            store.save(ExamSession("e", Subject.MATH, listOf(1), TEST_NOW, 3))
            model.enter()

            assertTrue(model.state.value.openExam)
            model.examOpened()
            assertFalse(model.state.value.openExam)
        }

    @Test
    fun failuresAreShownAndRetryRecovers() =
        runTest(dispatcher) {
            gateway.countsFailure = IOException("db")
            val model = model()
            assertEquals(SetupError.LOAD, model.state.value.error)

            gateway.countsFailure = null
            model.retry()
            assertEquals(21, model.state.value.available)

            gateway.candidatesFailure = IOException("db")
            model.start()
            assertEquals(SetupError.START, model.state.value.error)
            assertTrue(model.state.value.canStart)
        }

    @Test
    fun countsErrorSurvivesSubjectChangeUntilReadSucceeds() =
        runTest(dispatcher) {
            gateway.countsFailure = IOException("db")
            val model = model()

            model.selectSubject(Subject.SCIENCE)
            assertEquals(SetupError.LOAD, model.state.value.error)
            model.enter()
            assertEquals(SetupError.LOAD, model.state.value.error)

            gateway.countsFailure = null
            model.retry()
            assertNull(model.state.value.error)
            assertEquals(21, model.state.value.available)
        }

    @Test
    fun unreadableExamBlocksStartUntilReadSucceeds() =
        runTest(dispatcher) {
            val file = File(directory, "exam-session.json").apply { mkdirs() }
            val model = model()

            model.enter()
            assertEquals(SetupError.LOAD, model.state.value.error)
            assertFalse(model.state.value.canStart)
            model.selectSubject(Subject.MATH)
            model.setCount(2)
            assertEquals(SetupError.LOAD, model.state.value.error)
            assertFalse(model.state.value.canStart)

            assertTrue(file.delete())
            model.retry()
            assertNull(model.state.value.error)
            assertTrue(model.state.value.canStart)
        }
}
