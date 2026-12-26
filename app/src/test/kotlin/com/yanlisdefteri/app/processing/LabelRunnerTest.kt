package com.yanlisdefteri.app.processing

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.TagState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LabelRunnerTest {
    private val harness = Harness()
    private val vision = harness.vision
    private val asked = mutableListOf<String>()
    private var image: (QuestionEntity) -> ByteArray? = { byteArrayOf(1) }
    private val runner =
        LabelRunner(harness.data.questions, vision) {
            asked += it.id
            image(it)
        }

    private suspend fun pending(count: Int): List<String> {
        vision.fallback = VisionOutcome.Offline
        harness.add(count)
        harness.run()
        vision.fallback = analysis()
        vision.analyzeCalls = 0
        return harness.questions().map { it.id }
    }

    private suspend fun states() = harness.questions().map { it.tagState }

    @Test
    fun labelsEveryPendingQuestionWithTheMainOneIncludingOnesAddedMeanwhile() =
        runBlocking<Unit> {
            pending(2)
            var added = false
            vision.onAnalyze = {
                if (!added) {
                    added = true
                    val main = vision.fallback
                    pending(1)
                    vision.fallback = main
                }
            }
            vision.fallback = analysis(aiQuestion(main = false, subject = Subject.ENGLISH), aiQuestion())

            val result = runner.run()

            assertEquals(LabelRunResult.COMPLETED, result)
            assertEquals(3, asked.size)
            // Sonradan eklenen ayrı partidedir; bütün defter okunur.
            val all =
                harness.data.questions
                    .observeByStatus(QuestionStatus.SAVED)
                    .first()
            assertEquals(List(3) { TagState.DONE }, all.map { it.tagState })
            assertEquals(setOf(Subject.MATH), all.map { it.subject }.toSet())
        }

    @Test
    fun withoutAMainQuestionTheFirstOneLabels() =
        runBlocking<Unit> {
            pending(1)
            vision.fallback = analysis(aiQuestion(main = false, subject = Subject.ENGLISH, topicId = null))

            runner.run()

            assertEquals(Subject.ENGLISH, harness.questions().single().subject)
        }

    @Test
    fun networkFailureEndsTheRunForRetryAndRejectionStopsIt() =
        runBlocking<Unit> {
            pending(2)
            val expected =
                mapOf(
                    VisionOutcome.Offline to LabelRunResult.RETRY_LATER,
                    VisionOutcome.Temporary to LabelRunResult.RETRY_LATER,
                    VisionOutcome.Rejected to LabelRunResult.STOPPED,
                    VisionOutcome.NotConfigured to LabelRunResult.STOPPED,
                )
            expected.forEach { (outcome, result) ->
                asked.clear()
                vision.fallback = outcome

                assertEquals(result, runner.run())
                assertEquals(1, asked.size)
                assertEquals(List(2) { TagState.PENDING }, states())
            }
        }

    @Test
    fun secondUnreadableAnswerNoQuestionOrMissingFileMarksFailed() =
        runBlocking<Unit> {
            val ids = pending(4)
            val (unreadable, empty, missing) = ids
            image = { if (it.id == missing) null else byteArrayOf(1) }
            vision.analyses.addAll(
                listOf(VisionOutcome.Unreadable, VisionOutcome.Unreadable, analysis(*emptyArray()), VisionOutcome.Unreadable),
            )

            assertEquals(LabelRunResult.COMPLETED, runner.run())

            val states = harness.questions().associate { it.id to it.tagState }
            assertEquals(TagState.FAILED, states[unreadable])
            assertEquals(TagState.FAILED, states[empty])
            assertEquals(TagState.FAILED, states[missing])
            assertEquals(TagState.DONE, states[ids.last()])
        }

    @Test
    fun brokenQuestionIsSkippedAndStaysPending() =
        runBlocking<Unit> {
            val (broken, slow) = pending(3)
            image = {
                when (it.id) {
                    broken -> error("bozuk")
                    slow -> throw OutOfMemoryError()
                    else -> byteArrayOf(1)
                }
            }

            assertEquals(LabelRunResult.COMPLETED, runner.run())
            assertEquals(listOf(TagState.PENDING, TagState.PENDING, TagState.DONE), states())
        }

    @Test
    fun leakedTimeoutSkipsOnlyThatQuestion() =
        runBlocking<Unit> {
            pending(2)
            var first = true
            vision.onAnalyze = {
                if (first) {
                    first = false
                    throw leakedTimeout()
                }
            }

            assertEquals(LabelRunResult.COMPLETED, runner.run())
            assertEquals(listOf(TagState.PENDING, TagState.DONE), states())
        }

    @Test
    fun cancellationPropagatesWithoutWriting() =
        runBlocking<Unit> {
            pending(1)
            val started = CompletableDeferred<Unit>()
            vision.onAnalyze = {
                started.complete(Unit)
                awaitCancellation()
            }
            val job = launch { runner.run() }
            started.await()

            job.cancelAndJoin()

            assertEquals(
                1,
                harness.data.questions
                    .observePendingTags()
                    .first()
                    .size,
            )
        }
}
