package com.yanlisdefteri.app.scan

import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.core.qr.QrPayload
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException
import java.time.LocalDate

private class FakeQuestions : ScannedQuestions {
    val records = mutableListOf<Pair<String, Boolean>>()
    var lookups = 0
    var findFailure: Exception? = null
    var recordFailure: Exception? = null
    var findGate: CompletableDeferred<Unit>? = null
    var recordGate: CompletableDeferred<Unit>? = null

    var gone = false

    override suspend fun find(id: String): ScannedQuestion? {
        lookups++
        findGate?.await()
        findFailure?.let { throw it }
        return question(id).takeIf { id != MISSING }
    }

    override suspend fun record(
        id: String,
        solved: Boolean,
    ): Boolean {
        recordGate?.await()
        recordFailure?.let { throw it }
        if (gone) return false
        records += id to solved
        return true
    }
}

private const val MISSING = "900"

private fun question(id: String) = ScannedQuestion(id, "Olasılık", "Banka", LocalDate.of(2026, 12, 25), File("yok"))

private fun code(
    content: String,
    at: Float = 0.5f,
) = DetectedCode(content, listOf(FramePoint(at, at)))

private val first = code(QrPayload.encode("1"))
private val second = code(QrPayload.encode("2"), 0.2f)

@OptIn(ExperimentalCoroutinesApi::class)
class ScanViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val questions = FakeQuestions()
    private var clock = 10_000L
    private lateinit var model: ScanViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        model = ScanViewModel(questions) { clock }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun settle() = dispatcher.scheduler.advanceUntilIdle()

    private fun see(
        vararg codes: DetectedCode,
        after: Long = 0,
    ) {
        clock += after
        model.onCodes(codes.toList())
        dispatcher.scheduler.runCurrent()
    }

    private val foundId get() = (model.state.value as? ScanState.Found)?.question?.id

    private val notice get() = (model.state.value as ScanState.Searching).notice

    @Test
    fun opensNearestQuestionAndIgnoresLaterFrames() =
        runTest(dispatcher) {
            see(first, second)
            see(second)
            see(code("başka"))

            assertEquals("1", foundId)
            assertEquals(1, questions.lookups)
        }

    @Test
    @Covers("KRK-03", "KRK-04")
    fun recordsEachAnswerOnceDespiteDoubleTap() =
        runTest(dispatcher) {
            for ((index, solved) in listOf(true, false).withIndex()) {
                see(code(QrPayload.encode("${index + 1}")), after = CODE_LEAVE_MS)
                model.answer(solved)
                model.answer(solved)
                model.answer(!solved)
                dispatcher.scheduler.runCurrent()
                assertEquals(if (solved) ScanNotice.SOLVED else ScanNotice.UNSOLVED, notice)
                advanceTimeBy(CONFIRMATION_MS + 1)
                assertNull(notice)
            }

            assertEquals(listOf("1" to true, "2" to false), questions.records)
        }

    @Test
    fun recordedCodeStaysClosedUntilItLeavesView() =
        runTest(dispatcher) {
            see(first)
            model.answer(true)
            settle()

            repeat(10) { see(first, after = CODE_LEAVE_MS / 2) }
            // Tek tük okunamayan kare ayrılma sayılmaz.
            see(after = CODE_LEAVE_MS / 2)
            see(first, after = 1)
            assertNull(foundId)

            see(after = CODE_LEAVE_MS)
            see(first, after = 1)
            settle()

            assertEquals("1", foundId)
        }

    @Test
    fun differentCodeOpensWhileRecordedOneStaysClosed() =
        runTest(dispatcher) {
            see(first)
            model.answer(true)
            settle()

            see(first, second)
            assertNull(foundId)
            see(second, first)
            settle()
            assertEquals("2", foundId)
            model.answer(false)
            settle()

            see(first, second, after = 100)
            settle()
            assertNull(foundId)
        }

    @Test
    fun foreignCodeShowsNoticeUntilItLeaves() =
        runTest(dispatcher) {
            see(code("https://example.org"))
            assertEquals(ScanNotice.FOREIGN_CODE, notice)
            see(after = CODE_LEAVE_MS / 2)
            assertEquals(ScanNotice.FOREIGN_CODE, notice)
            see(after = CODE_LEAVE_MS)

            assertNull(notice)
            assertEquals(0, questions.lookups)
        }

    @Test
    fun missingQuestionIsLookedUpOnceWhileInView() =
        runTest(dispatcher) {
            repeat(5) { see(code(QrPayload.encode(MISSING)), after = 100) }

            assertEquals(ScanNotice.MISSING_QUESTION, notice)
            assertEquals(1, questions.lookups)
            see(first)
            assertEquals("1", foundId)
        }

    @Test
    fun failedLookupIsRetriedAfterCodeReturns() =
        runTest(dispatcher) {
            questions.findFailure = IOException("disk")
            see(first)
            assertEquals(ScanNotice.LOOKUP_FAILED, notice)

            questions.findFailure = null
            see(first, after = 100)
            assertNull(foundId)
            see(after = CODE_LEAVE_MS)
            see(first, after = 1)

            assertEquals("1", foundId)
        }

    @Test
    fun slowLookupIsNotOvertakenByAnotherCode() =
        runTest(dispatcher) {
            val gate = CompletableDeferred<Unit>()
            questions.findGate = gate
            see(first)
            see(second)
            see(code("yabancı"))
            assertNull(notice)
            gate.complete(Unit)
            settle()

            assertEquals("1", foundId)
            assertEquals(1, questions.lookups)
        }

    @Test
    fun savingAndFailureKeepTheQuestion() =
        runTest(dispatcher) {
            val gate = CompletableDeferred<Unit>()
            questions.recordGate = gate
            questions.recordFailure = IOException("dolu")
            see(first)
            model.answer(true)
            assertEquals(true, (model.state.value as ScanState.Found).saving)
            gate.complete(Unit)
            settle()

            val failed = model.state.value as ScanState.Found
            assertEquals(listOf(false, true), listOf(failed.saving, failed.saveFailed))

            questions.recordFailure = null
            model.answer(false)
            settle()

            assertEquals(listOf("1" to false), questions.records)
            assertNull(notice)
        }

    @Test
    fun confirmationTimerDoesNotCloseNextQuestion() =
        runTest(dispatcher) {
            see(first)
            model.answer(true)
            dispatcher.scheduler.runCurrent()
            see(second)
            advanceUntilIdle()

            assertEquals("2", foundId)
        }

    @Test
    fun markersFollowShownCodeAndDropAfterHold() =
        runTest(dispatcher) {
            see(first)
            see(second, first)
            assertEquals(first.corners, model.markers.value)

            see(second, after = MARKER_HOLD_MS / 2)
            assertNotNull(model.markers.value)
            see(second, after = MARKER_HOLD_MS)

            assertNull(model.markers.value)
        }

    @Test
    fun answerWithoutQuestionRecordsNothing() =
        runTest(dispatcher) {
            model.answer(true)
            settle()

            assertEquals(emptyList<Pair<String, Boolean>>(), questions.records)
            assertNull(notice)
        }

    @Test
    fun dismissedCodeRecordsNothingAndStaysClosedUntilItLeaves() {
        model.onCodes(listOf(first))
        settle()

        model.dismiss()
        model.onCodes(listOf(first))
        settle()

        assertEquals(ScanState.Searching(), model.state.value)
        assertEquals(emptyList<Pair<String, Boolean>>(), questions.records)
        assertEquals(1, questions.lookups)
        clock += CODE_LEAVE_MS
        model.onCodes(emptyList())
        model.onCodes(listOf(first))
        settle()
        assertEquals(2, questions.lookups)
    }

    @Test
    fun dismissIsIgnoredWhileSaving() {
        questions.recordGate = CompletableDeferred()
        model.onCodes(listOf(first))
        settle()
        model.answer(true)
        settle()

        model.dismiss()

        assertNotNull(model.state.value as? ScanState.Found)
    }

    @Test
    fun newerCodeAsksToUpdateTheApp() =
        runTest(dispatcher) {
            see(code("yanlisdefteri:q2:abc"))

            assertEquals(ScanNotice.NEWER_VERSION, notice)
            assertEquals(0, questions.lookups)
        }

    @Test
    fun answerForAQuestionDeletedMeanwhileSaysMissing() =
        runTest(dispatcher) {
            see(first)
            questions.gone = true
            model.answer(true)
            dispatcher.scheduler.runCurrent()

            assertEquals(ScanNotice.MISSING_QUESTION, notice)
            assertEquals(emptyList<Pair<String, Boolean>>(), questions.records)
        }
}
