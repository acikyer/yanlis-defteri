package com.yanlisdefteri.app.exam

import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.FakeExamGateway
import com.yanlisdefteri.app.testing.TEST_NOW
import com.yanlisdefteri.app.testing.TestClock
import com.yanlisdefteri.app.testing.examQuestions
import com.yanlisdefteri.app.testing.testDirectory
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import java.time.LocalDate
import kotlin.coroutines.CoroutineContext

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class ExamViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val gateway = FakeExamGateway(mapOf(Subject.MATH to examQuestions(3)))
    private val directory = testDirectory("vm")
    private val store = ExamStore(directory, dispatcher)
    private val clock = TestClock()
    private val models = mutableListOf<ExamViewModel>()
    private val session = ExamSession("e1", Subject.MATH, listOf(1, 2, 3), TEST_NOW, 9)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun exam(block: suspend TestScope.() -> Unit) =
        runTest(dispatcher) {
            try {
                block()
            } finally {
                models.forEach { it.viewModelScope.cancel() }
            }
        }

    private fun model() = ExamViewModel(gateway, store, clock).also { models.add(it) }

    private fun ExamViewModel.solving() = state.value as ExamUiState.Solving

    private fun ExamViewModel.marking() = state.value as ExamUiState.Marking

    private suspend fun markingModel(): ExamViewModel {
        store.save(session.copy(phase = ExamPhase.MARKING))
        return model()
    }

    @Test
    fun positionIsPersistedAndSurvivesRecreation() =
        exam {
            store.save(session)
            val first = model()

            first.select(2)
            first.select(7)

            assertEquals(2, store.load()?.position)
            assertEquals(2, model().solving().position)
        }

    @Test
    fun clockDrivesCountdownAndTimeUpMovesToMarking() =
        exam {
            store.save(session)
            val model = model()
            assertEquals(540, model.solving().remainingSeconds)

            clock.advanceSeconds(539)
            advanceTimeBy(300)
            assertEquals(1, model.solving().remainingSeconds)

            clock.advanceSeconds(1)
            advanceTimeBy(300)
            assertTrue(model.marking().timeUp)
            assertEquals(ExamPhase.MARKING, store.load()?.phase)
        }

    @Test
    fun earlyFinishIsNotTimeUp() =
        exam {
            store.save(session)
            val model = model()

            model.finish()

            assertEquals(false, model.marking().timeUp)
            assertEquals(false, store.load()?.timeUp)
        }

    @Test
    fun marksAreWrittenImmediatelyAndUnmarkedBlockSaving() =
        exam {
            val model = markingModel()

            model.mark(2, true)
            model.save()
            model.save()

            assertEquals(mapOf(2L to true), store.load()?.marks)
            assertEquals(2, model.marking().blockedAttempts)
            assertEquals(2, model.marking().unmarkedCount)
            assertEquals(0, model.marking().firstUnmarkedIndex)
            assertEquals(0, gateway.recordCalls)
        }

    @Test
    fun saveRecordsOnceEvenWithDoubleTapThenDeletesFile() =
        exam {
            val model = markingModel()
            (1L..3L).forEach { model.mark(it, it != 2L) }
            val gate = CompletableDeferred<Unit>()
            gateway.recordGate = gate

            model.save()
            model.save()
            model.mark(1, false)
            model.quit()
            assertTrue(model.marking().saving)
            gate.complete(Unit)

            assertEquals(ExamUiState.Saved, model.state.value)
            assertEquals(1, gateway.recordCalls)
            val results = mapOf(1L to true, 2L to false, 3L to true)
            assertEquals(Triple("e1", results, LocalDate.of(2026, 12, 26)), gateway.recorded.single())
            assertNull(store.load())
        }

    @Test
    fun failedSaveKeepsMarksAndCanBeRetried() =
        exam {
            val model = markingModel()
            (1L..3L).forEach { model.mark(it, true) }
            gateway.recordFailure = IOException("disk")

            model.save()

            assertEquals(ExamError.SAVE, model.marking().error)
            assertEquals(3, model.marking().marks.size)
            assertEquals(3, store.load()?.marks?.size)
            gateway.recordFailure = null
            model.save()
            assertEquals(ExamUiState.Saved, model.state.value)
            assertEquals("e1", gateway.recorded.single().first)
        }

    @Test
    fun quitDeletesSessionWithoutRecording() =
        exam {
            store.save(session)
            val model = model()

            model.quit()
            advanceTimeBy(1000)

            assertEquals(ExamUiState.Closed, model.state.value)
            assertNull(store.load())
            assertEquals(0, gateway.recordCalls)
        }

    @Test
    fun failedQuitKeepsExamAndSaysWhy() =
        exam {
            store.save(session)
            val model = model()
            blockStoreFile()

            model.quit()

            assertEquals(ExamError.STORE, model.solving().error)
        }

    @Test
    fun deletedQuestionsDropAndEmptyExamCloses() =
        exam {
            store.save(session.copy(questionIds = listOf(1, 99, 3)))
            assertEquals(listOf(1L, 3L), model().solving().questions.map { it.questionId })
            assertEquals(listOf(1L, 3L), store.load()?.questionIds)

            store.save(session.copy(questionIds = listOf(98, 99)))
            assertEquals(ExamUiState.AllDeleted, model().state.value)
            assertNull(store.load())
        }

    @Test
    fun missingSessionClosesAndGatewayFailureCanBeRetried() =
        exam {
            assertEquals(ExamUiState.Closed, model().state.value)

            store.save(session)
            gateway.questionsFailure = IOException("db")
            val model = model()
            assertEquals(ExamUiState.LoadFailed, model.state.value)
            assertNotNull(store.load())

            gateway.questionsFailure = null
            model.load()
            assertEquals(3, model.solving().questions.size)
        }

    @Test
    fun writeFailureIsVisible() =
        exam {
            store.save(session)
            val model = model()
            // Kayıt yolunu klasörle kapatmak her ortamda yazmayı düşürür.
            File(directory, "exam-session.json").delete()
            File(directory, "exam-session.json.new").mkdirs()

            model.select(1)

            assertEquals(ExamError.STORE, model.solving().error)
            assertEquals(1, model.solving().position)
        }

    @Test
    fun tickDuringFailingQuitDoesNotFreezeCountdown() {
        val main = StandardTestDispatcher()
        Dispatchers.setMain(main)
        val io = HoldingDispatcher()
        val held = ExamStore(directory, io)
        runTest(main) {
            held.save(session)
            val model = ExamViewModel(gateway, held, clock).also { models.add(it) }
            runCurrent()
            io.holding = true

            model.quit()
            runCurrent()
            advanceTimeBy(600)
            blockStoreFile()
            io.releaseNext()
            runCurrent()
            assertEquals(ExamError.STORE, model.solving().error)

            clock.advanceSeconds(60)
            advanceTimeBy(300)
            assertEquals(480, model.solving().remainingSeconds)
            model.viewModelScope.cancel()
        }
    }

    @Test
    fun failedDeleteAfterRecordingLocksMarksAndOnlyRetriesDelete() =
        exam {
            val io = HoldingDispatcher()
            val held = ExamStore(directory, io)
            held.save(session.copy(phase = ExamPhase.MARKING, marks = mapOf(1L to true, 2L to true, 3L to true)))
            val model = ExamViewModel(gateway, held, clock).also { models.add(it) }
            io.holding = true

            model.save()
            io.releaseNext()
            io.holding = false
            val written = File(directory, "exam-session.json").readText()
            assertTrue(store.load()?.recorded == true)
            io.holding = true
            blockStoreFile()
            io.releaseNext()
            io.holding = false

            assertTrue(model.marking().recorded)
            assertEquals(false, model.marking().saving)
            model.mark(1, false)
            assertEquals(true, model.marking().marks[1L])
            model.save()
            assertTrue(model.marking().recorded)
            assertEquals(1, gateway.recordCalls)

            // Süreç ölümü: silinemeyen kayıt diskte duruyor.
            unblockStoreFile(written)
            val restored = model()
            assertTrue(restored.marking().recorded)
            restored.mark(1, false)
            restored.save()

            assertEquals(ExamUiState.Saved, restored.state.value)
            assertEquals(1, gateway.recordCalls)
            assertNull(store.load())
        }

    @Test
    fun recordingSameExamAgainAfterProcessDeathIsHarmless() =
        exam {
            val marks = mapOf(1L to true, 2L to false, 3L to true)
            gateway.recordResults("e1", marks, LocalDate.of(2026, 12, 26))
            store.save(session.copy(phase = ExamPhase.MARKING, marks = marks))
            val model = model()

            model.save()

            assertEquals(ExamUiState.Saved, model.state.value)
            assertEquals(2, gateway.recordCalls)
            assertEquals(1, gateway.recorded.size)
            assertNull(store.load())
        }

    // Dolu klasör silinemez.
    private fun blockStoreFile() {
        val file = File(directory, "exam-session.json")
        file.delete()
        assertTrue(File(file, "dolu").mkdirs())
    }

    private fun unblockStoreFile(content: String) {
        val file = File(directory, "exam-session.json")
        assertTrue(file.deleteRecursively())
        file.writeText(content)
    }
}

/** `holding` açıkken işler sırada bekler; testler tek tek bırakır. */
private class HoldingDispatcher : CoroutineDispatcher() {
    var holding = false
    private val queue = ArrayDeque<Runnable>()

    override fun dispatch(
        context: CoroutineContext,
        block: Runnable,
    ) {
        if (holding) queue.add(block) else block.run()
    }

    fun releaseNext() = queue.removeFirst().run()
}
