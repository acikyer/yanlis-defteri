package com.yanlisdefteri.app.processing

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.data.db.TagState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Yanıt geliyor ama okunamıyor ya da içinde soru yok. */
@RunWith(AndroidJUnit4::class)
class LabelRunnerUnusableAnswerTest {
    private val harness = Harness()
    private val vision = harness.vision
    private val cursor = MemoryLabelCursor()
    private var image: (String) -> ByteArray = { byteArrayOf(1) }
    private val runner = newRunner()

    private fun newRunner() = LabelRunner(harness.data.questions, vision, cursor, harness.problems) { image(it.id) }

    private suspend fun pending(count: Int): List<String> {
        vision.fallback = VisionOutcome.Offline
        harness.add(count)
        harness.run()
        vision.fallback = analysis()
        vision.analyzeCalls = 0
        return harness.questions().map { it.id }
    }

    private suspend fun states() = harness.questions().map { it.tagState }

    /** Görselin ilk baytı sorunun sırasıdır; [broken] sıradakiler hiç okunamaz. */
    private fun breakQuestions(
        ids: List<String>,
        broken: Set<Int>,
    ) {
        image = { byteArrayOf(ids.indexOf(it).toByte()) }
        vision.byImage = { bytes -> VisionOutcome.Unreadable.takeIf { bytes[0].toInt() in broken } }
    }

    @Test
    fun alwaysUnusableAnswersStopTheRunAndKeepEveryQuestionPending() =
        runBlocking<Unit> {
            pending(3)
            // Okunamayan yanıt soru başına bir kez yeniden sorulur, boş liste sorulmaz.
            val expected = mapOf(VisionOutcome.Unreadable to 4, analysis(*emptyArray()) to 2)
            expected.forEach { (outcome, calls) ->
                cursor.lastSkippedId = null
                vision.analyzeCalls = 0
                vision.fallback = outcome

                assertEquals("$outcome", LabelRunResult.STOPPED, runner.run())

                assertEquals("$outcome", calls, vision.analyzeCalls)
                assertEquals("$outcome", List(3) { TagState.PENDING }, states())
            }

            vision.fallback = analysis()
            assertEquals(LabelRunResult.COMPLETED, newRunner().run())
            assertEquals(List(3) { TagState.DONE }, states())
        }

    @Test
    fun onlyTheUnreadableQuestionFailsWhereverItStands() =
        runBlocking<Unit> {
            (0..2).forEach { broken ->
                cursor.lastSkippedId = null
                val ids = pending(3).takeLast(3)
                breakQuestions(ids, setOf(broken))

                assertEquals(LabelRunResult.COMPLETED, runner.run())

                val states =
                    ids.map {
                        harness.data.questions
                            .get(it)
                            ?.tagState
                    }
                val expected = List(3) { if (it == broken) TagState.FAILED else TagState.DONE }
                assertEquals("$broken", expected, states)
                vision.byImage = { null }
                harness.data.questions.delete(ids)
            }
        }

    @Test
    fun loneUnreadableQuestionStaysPendingAfterOneBoundedRun() =
        runBlocking<Unit> {
            pending(1)
            vision.fallback = VisionOutcome.Unreadable

            assertEquals(LabelRunResult.COMPLETED, runner.run())

            assertEquals(2, vision.analyzeCalls)
            assertEquals(listOf(TagState.PENDING), states())
        }

    @Test
    fun twoUnreadableQuestionsStayPendingWithoutBlockingTheOnesBehind() =
        runBlocking<Unit> {
            val ids = pending(4)
            breakQuestions(ids, setOf(0, 1))

            assertEquals(LabelRunResult.STOPPED, runner.run())
            assertEquals(List(4) { TagState.PENDING }, states())
            newRunner().run()

            assertEquals(listOf(TagState.PENDING, TagState.PENDING, TagState.DONE, TagState.DONE), states())
        }
}
