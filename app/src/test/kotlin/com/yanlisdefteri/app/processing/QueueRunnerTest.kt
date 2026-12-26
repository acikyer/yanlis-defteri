package com.yanlisdefteri.app.processing

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class QueueRunnerTest {
    private val editor = FakePhotoEditor()
    private val vision = FakeVision()

    private fun runner(queue: PhotoQueue) = QueueRunner(queue, editor, vision)

    @Test
    fun recoversThenProcessesInOrderIncludingPhotosAddedMeanwhile() =
        runTest {
            val queue = FakePhotoQueue(photo(1), photo(2))
            editor.planned = {
                if (it.id == 1L) queue.add(photo(3))
                listOf(EditedQuestion("plan${it.id}.jpg"))
            }

            runner(queue).run()

            assertEquals(listOf("recover", "claim 1", "claim 2", "claim 3"), queue.claimEvents())
            assertEquals(setOf(1L, 2L, 3L), queue.completed.keys)
        }

    @Test
    fun failingPhotoIsRetriedAfterOthersAndFailsOnThirdAttempt() =
        runTest {
            val queue = FakePhotoQueue(photo(1), photo(2))
            editor.inspection = { if (it.id == 1L) error("bozuk dosya") else Inspection.Usable }

            runner(queue).run()

            assertEquals(listOf("recover", "claim 1", "claim 2", "claim 1", "claim 1"), queue.claimEvents())
            assertEquals(listOf(1L), queue.failed)
            assertEquals(setOf(2L), queue.completed.keys)
        }

    @Test
    fun photoThatKeptKillingTheProcessFailsUntouched() =
        runTest {
            val queue = FakePhotoQueue(photo(1, attempt = 3))
            editor.inspection = { error("açılmamalıydı") }

            runner(queue).run()

            assertEquals(listOf(1L), queue.failed)
            assertTrue(queue.queued().isEmpty())
            assertTrue(vision.analyzed.isEmpty())
        }

    @Test
    fun thirdAttemptIsStillProcessed() =
        runTest {
            val queue = FakePhotoQueue(photo(1, attempt = 2))

            runner(queue).run()

            assertEquals(setOf(1L), queue.completed.keys)
        }

    @Test
    fun outOfMemoryCountsAsPhotoFailure() =
        runTest {
            val queue = FakePhotoQueue(photo(1), photo(2))
            editor.inspection = { if (it.id == 1L) throw OutOfMemoryError() else Inspection.Usable }

            runner(queue).run()

            assertEquals(listOf(1L), queue.failed)
            assertEquals(setOf(2L), queue.completed.keys)
        }

    @Test
    fun otherErrorsAreThrown() {
        val queue = FakePhotoQueue(photo(1))
        editor.inspection = { throw StackOverflowError() }

        assertThrows(StackOverflowError::class.java) { runTest { runner(queue).run() } }
        assertTrue(queue.failed.isEmpty())
    }

    @Test
    fun cancellationReleasesThePhotoAndPropagates() =
        runTest {
            val queue = FakePhotoQueue(photo(1), photo(2))
            editor.beforeStandard = { awaitCancellation() }
            vision.fallback = VisionOutcome.Offline
            var thrown: Throwable? = null
            val job =
                launch {
                    try {
                        runner(queue).run()
                    } catch (e: CancellationException) {
                        thrown = e
                        throw e
                    }
                }
            runCurrent()

            job.cancelAndJoin()

            assertEquals(listOf(1L), queue.released)
            assertEquals(listOf(photo(1), photo(2)), queue.queued())
            assertTrue(thrown is CancellationException)
            assertTrue(queue.failed.isEmpty())
        }

    @Test
    fun timeoutLeakingFromAPortCountsAsPhotoFailure() =
        runTest {
            val queue = FakePhotoQueue(photo(1), photo(2))
            editor.inspection = { if (it.id == 1L) throw leakedTimeout() else Inspection.Usable }

            runner(queue).run()

            assertEquals(listOf(1L), queue.failed)
            assertTrue(queue.released.isEmpty())
            assertEquals(setOf(2L), queue.completed.keys)
        }

    @Test
    fun cancellationWhileClaimingReleasesTheClaimedPhoto() =
        runTest {
            val queue = FakePhotoQueue(photo(1))
            val gate = CompletableDeferred<Unit>()
            queue.onClaimed = { gate.await() }
            editor.inspection = { error("açılmamalıydı") }
            val job = launch { runner(queue).run() }
            runCurrent()

            job.cancel()
            gate.complete(Unit)
            job.join()

            assertEquals(listOf(1L), queue.released)
            assertEquals(listOf(photo(1)), queue.queued())
            assertTrue(queue.completed.isEmpty())
        }
}
