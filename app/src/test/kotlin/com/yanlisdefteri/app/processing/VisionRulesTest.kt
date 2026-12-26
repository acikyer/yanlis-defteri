package com.yanlisdefteri.app.processing

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VisionRulesTest {
    private val editor = FakePhotoEditor()
    private val vision = FakeVision()

    private suspend fun process(vararg photos: QueuedPhoto): FakePhotoQueue {
        val queue = FakePhotoQueue(*photos)
        QueueRunner(queue, editor, vision).run()
        return queue
    }

    private fun standard(id: Long) = ProcessedQuestion("standard$id.jpg", null, lowQuality = false)

    @Test
    fun unusablePhotoAsksForRetakeWithoutCallingAssistant() =
        runTest {
            editor.inspection = { Inspection.Unusable(RetakeReason.BLURRY) }

            val queue = process(photo(1))

            assertEquals(mapOf(1L to RetakeReason.BLURRY), queue.retaken)
            assertTrue(vision.analyzed.isEmpty())
        }

    @Test
    fun forcedPhotoIsSavedAsLowQualityDespiteBothRetakeSignals() =
        runTest {
            editor.inspection = { Inspection.Unusable(RetakeReason.BLURRY) }
            vision.fallback = analysis(retake = RetakeReason.TOO_DARK)

            val queue = process(photo(1, forced = true))

            val expected = ProcessedQuestion("plan1.jpg", mathLabels, lowQuality = true)
            assertEquals(Completion(listOf(expected), labelsPending = false), queue.completed[1L])
            assertTrue(queue.retaken.isEmpty())
        }

    @Test
    fun assistantRetakeIsHonoured() =
        runTest {
            vision.fallback = analysis(retake = RetakeReason.CUT_OFF)

            val queue = process(photo(1))

            assertEquals(mapOf(1L to RetakeReason.CUT_OFF), queue.retaken)
            assertTrue(queue.completed.isEmpty())
        }

    @Test
    fun planAndLabelsAreAppliedPerQuestion() =
        runTest {
            vision.fallback = analysis(labels = listOf(mathLabels, scienceLabels))
            editor.planned = { listOf(EditedQuestion("a.jpg"), EditedQuestion("b.jpg")) }

            val queue = process(photo(1))

            val expected =
                listOf(
                    ProcessedQuestion("a.jpg", mathLabels, lowQuality = false),
                    ProcessedQuestion("b.jpg", scienceLabels, lowQuality = false),
                )
            assertEquals(Completion(expected, labelsPending = false), queue.completed[1L])
            assertTrue(editor.standardCalls.isEmpty())
        }

    @Test
    fun missingLabelLeavesQuestionPending() =
        runTest {
            vision.fallback = analysis(labels = emptyList())

            val queue = process(photo(1))

            assertEquals(true, queue.completed[1L]?.labelsPending)
        }

    @Test
    fun analysisWithoutPlanUsesStandardAndKeepsLabels() =
        runTest {
            vision.fallback = analysis(plan = null)

            val queue = process(photo(1))

            assertEquals(
                mathLabels,
                queue.completed[1L]
                    ?.questions
                    ?.single()
                    ?.labels,
            )
            assertEquals(listOf(1L), editor.standardCalls)
        }

    @Test
    fun unreachableOrUnusableAnswersSaveStandardWithPendingLabels() =
        runTest {
            val outcomes =
                listOf(VisionOutcome.Offline, VisionOutcome.Temporary, VisionOutcome.Rejected, VisionOutcome.Unreadable)
            outcomes.forEach { outcome ->
                vision.fallback = outcome

                val queue = process(photo(1))

                assertEquals("$outcome", Completion(listOf(standard(1)), labelsPending = true), queue.completed[1L])
            }
        }

    @Test
    fun unconfiguredAssistantSavesStandardWithLabelsOff() =
        runTest {
            vision.fallback = VisionOutcome.NotConfigured

            val queue = process(photo(1))

            assertEquals(Completion(listOf(standard(1)), labelsPending = false), queue.completed[1L])
        }

    @Test
    fun failingPlanFallsBackToStandardAndKeepsLabels() =
        runTest {
            editor.planned = { error("plan bozuk") }

            val queue = process(photo(1))

            val expected = ProcessedQuestion("standard1.jpg", mathLabels, lowQuality = false)
            assertEquals(Completion(listOf(expected), labelsPending = false), queue.completed[1L])
        }

    @Test
    fun twoConsecutiveNetworkFailuresStopCallsForTheRestOfTheRun() =
        runTest {
            vision.analyses.addAll(listOf(VisionOutcome.Offline, VisionOutcome.Temporary))

            val queue = process(photo(1), photo(2), photo(3))

            assertEquals(listOf(1, 2), vision.analyzed)
            assertEquals(Completion(listOf(standard(3)), labelsPending = true), queue.completed[3L])
        }

    @Test
    fun successResetsTheNetworkFailureCount() =
        runTest {
            vision.analyses.addAll(listOf(VisionOutcome.Offline, analysis(), VisionOutcome.Offline))

            process(photo(1), photo(2), photo(3), photo(4))

            assertEquals(listOf(1, 2, 3, 4), vision.analyzed)
        }

    @Test
    fun oneRejectionStopsCallsAndTheNextRunTriesAgain() =
        runTest {
            vision.analyses.add(VisionOutcome.Rejected)

            val queue = process(photo(1), photo(2))
            process(photo(3))

            assertEquals(listOf(1, 3), vision.analyzed)
            assertEquals(true, queue.completed[2L]?.labelsPending)
        }

    @Test
    fun planRunningOutOfMemoryOrTimeFallsBackToStandard() =
        runTest {
            val failures: List<suspend () -> Nothing> = listOf({ throw OutOfMemoryError() }, { throw leakedTimeout() })
            failures.forEach { failure ->
                editor.planned = { failure() }

                val queue = process(photo(1))

                val expected = ProcessedQuestion("standard1.jpg", mathLabels, lowQuality = false)
                assertEquals(Completion(listOf(expected), labelsPending = false), queue.completed[1L])
            }
        }
}
