package com.yanlisdefteri.app.processing

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class LabelRunnerTest {
    private val queue = FakeLabelQueue(1, 2, 3)
    private val vision = FakeVision()
    private val runner = LabelRunner(queue, vision)

    @Test
    fun labelsEveryPendingQuestionInOrder() =
        runTest {
            val result = runner.run()

            assertEquals(LabelRunResult.COMPLETED, result)
            assertEquals(listOf("q1.jpg", "q2.jpg", "q3.jpg"), vision.labelled)
            assertEquals(setOf(1L, 2L, 3L), queue.applied.keys)
        }

    @Test
    fun networkFailureEndsTheRunForRetry() =
        runTest {
            listOf(VisionOutcome.Offline, VisionOutcome.Temporary).forEach { outcome ->
                vision.labelled.clear()
                vision.labelOutcome = { outcome }

                assertEquals(LabelRunResult.RETRY_LATER, runner.run())
                assertEquals(listOf("q1.jpg"), vision.labelled)
            }
        }

    @Test
    fun rejectionOrMissingSetupStopsTheRun() =
        runTest {
            listOf(VisionOutcome.Rejected, VisionOutcome.NotConfigured).forEach { outcome ->
                vision.labelled.clear()
                vision.labelOutcome = { outcome }

                assertEquals(LabelRunResult.STOPPED, runner.run())
                assertEquals(listOf("q1.jpg"), vision.labelled)
            }
        }

    @Test
    fun unreadableAnswerMarksOnlyThatQuestion() =
        runTest {
            vision.labelOutcome = { if (it == "q2.jpg") VisionOutcome.Unreadable else VisionOutcome.Success(mathLabels) }

            assertEquals(LabelRunResult.COMPLETED, runner.run())
            assertEquals(listOf(2L), queue.unlabelable)
            assertEquals(setOf(1L, 3L), queue.applied.keys)
        }

    @Test
    fun brokenQuestionDoesNotBlockTheOthers() =
        runTest {
            vision.labelOutcome = { if (it == "q1.jpg") error("dosya yok") else VisionOutcome.Success(mathLabels) }

            assertEquals(LabelRunResult.COMPLETED, runner.run())
            assertEquals(setOf(2L, 3L), queue.applied.keys)
            assertTrue(queue.hasPending())
            assertTrue(queue.unlabelable.isEmpty())
        }

    @Test
    fun cancellationPropagatesWithoutWriting() =
        runTest {
            vision.labelOutcome = { awaitCancellation() }
            val job = launch { runner.run() }
            runCurrent()

            job.cancelAndJoin()

            assertEquals(listOf("q1.jpg"), vision.labelled)
            assertTrue(queue.applied.isEmpty())
        }

    @Test
    fun timeoutLeakingFromTheAssistantSkipsOnlyThatQuestion() =
        runTest {
            vision.labelOutcome = { if (it == "q1.jpg") throw leakedTimeout() else VisionOutcome.Success(mathLabels) }

            assertEquals(LabelRunResult.COMPLETED, runner.run())
            assertEquals(setOf(2L, 3L), queue.applied.keys)
        }
}
