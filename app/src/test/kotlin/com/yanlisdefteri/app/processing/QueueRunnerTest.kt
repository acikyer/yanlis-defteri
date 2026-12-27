package com.yanlisdefteri.app.processing

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.db.ProcessingStep
import com.yanlisdefteri.data.db.QuestionStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QueueRunnerTest {
    private val harness = Harness()
    private val editor = harness.editor

    @Test
    fun processesInOrderIncludingPhotosAddedMeanwhileAndWritesSteps() =
        runBlocking<Unit> {
            val ids = harness.add(2).toMutableList()
            editor.beforeRender = { photo, _ -> if (photo.id == ids[0] && ids.size == 2) ids += harness.add() }

            harness.run()

            assertEquals(ids, editor.opened)
            assertEquals(ids, harness.queue.completeCalls)
            val expected =
                listOf(
                    ProcessingStep.MEASURING,
                    ProcessingStep.ANALYZING,
                    ProcessingStep.CROPPING,
                    ProcessingStep.STRAIGHTENING,
                    ProcessingStep.CHECKING,
                    ProcessingStep.SAVING,
                )
            assertEquals(expected, harness.queue.steps.take(expected.size))
            assertEquals(0, editor.openSessions)
            assertEquals(0, editor.openRenders)
        }

    @Test
    fun ofTwoIdenticalPhotosInOneBatchOnlyTheLaterDraftIsMarked() =
        runBlocking<Unit> {
            editor.hash = { _, _ -> byteArrayOf(5) }
            val ids = harness.add(2)

            harness.run()

            val (first, second) = harness.questions()
            assertEquals(ids, listOf(first.photoId, second.photoId))
            assertEquals(listOf(QuestionStatus.DRAFT, QuestionStatus.DRAFT), listOf(first.status, second.status))
            assertNull(first.duplicateOfId)
            assertEquals(first.id, second.duplicateOfId)
        }

    @Test
    fun failingPhotoIsGivenUpByTheDataLayerAfterThreeAttempts() =
        runBlocking<Unit> {
            val (broken, fine) = harness.add(2)
            editor.inspection = { if (it.id == broken) error("bozuk dosya") else null }

            harness.run()

            assertEquals(3, editor.opened.count { it == broken })
            assertEquals(PhotoState.FAILED, harness.photo(broken).state)
            assertEquals(PhotoState.DONE, harness.photo(fine).state)
            assertEquals(0, editor.openSessions)
        }

    @Test
    fun leftOverProcessingPhotoIsRecovered() =
        runBlocking<Unit> {
            val id = harness.add().single()
            harness.queue.claimNext()

            harness.run()

            assertEquals(PhotoState.DONE, harness.photo(id).state)
            assertEquals(2, harness.photo(id).attempts)
        }

    @Test
    fun outOfMemoryAndLeakedTimeoutCountAsPhotoFailure() =
        runBlocking<Unit> {
            val (memory, timeout) = harness.add(2)
            editor.inspection = { if (it.id == memory) throw OutOfMemoryError() else throw leakedTimeout() }

            harness.run()

            assertEquals(PhotoState.FAILED, harness.photo(memory).state)
            assertEquals(PhotoState.FAILED, harness.photo(timeout).state)
        }

    @Test
    fun otherErrorsAreThrown() {
        runBlocking { harness.add() }
        editor.inspection = { throw StackOverflowError() }

        assertThrows(StackOverflowError::class.java) { runBlocking { harness.run() } }
    }

    @Test
    fun cancellationReleasesThePhotoWithoutSpendingAnAttemptAndDeletesFiles() =
        runBlocking<Unit> {
            val id = harness.add(regions = listOf(box(0.0, 0.0, 1.0, 0.4), box(0.0, 0.5, 1.0, 0.9))).single()
            val started = CompletableDeferred<Unit>()
            editor.beforeRender = { _, _ ->
                if (editor.rendered.size == 1) {
                    started.complete(Unit)
                    awaitCancellation()
                }
            }
            var thrown: Throwable? = null
            val job =
                launch {
                    try {
                        harness.run()
                    } catch (e: CancellationException) {
                        thrown = e
                        throw e
                    }
                }
            started.await()

            job.cancelAndJoin()

            assertTrue(thrown is CancellationException)
            assertEquals(PhotoState.QUEUED, harness.photo(id).state)
            assertEquals(0, harness.photo(id).attempts)
            assertTrue(harness.storedFiles().isEmpty())
            assertEquals(0, editor.openSessions)
        }

    @Test
    fun cancellationSeenWhileLeavingTheClaimStillReleasesThePhoto() =
        runBlocking<Unit> {
            val id = harness.add().single()
            val claimed = CompletableDeferred<Unit>()
            val gate = CompletableDeferred<Unit>()
            harness.queue.onClaimed = {
                // Bitmemiş alt iş, iptalin bloktan çıkışta fırlatılmasına yol açar.
                CoroutineScope(currentCoroutineContext()).launch { gate.await() }
                claimed.complete(Unit)
            }
            val job = launch { harness.run() }
            claimed.await()

            job.cancel()
            gate.complete(Unit)
            job.join()

            assertEquals(PhotoState.QUEUED, harness.photo(id).state)
            assertEquals(0, harness.photo(id).attempts)
        }

    @Test
    fun cancellationWhileClaimingReleasesTheClaimedPhoto() =
        runBlocking<Unit> {
            val id = harness.add().single()
            val claimed = CompletableDeferred<Unit>()
            val gate = CompletableDeferred<Unit>()
            harness.queue.onClaimed = {
                claimed.complete(Unit)
                withContext(NonCancellable) { gate.await() }
            }
            val job = launch { harness.run() }
            claimed.await()

            job.cancel()
            gate.complete(Unit)
            job.join()

            assertTrue(editor.opened.isEmpty())
            assertEquals(PhotoState.QUEUED, harness.photo(id).state)
            assertEquals(0, harness.photo(id).attempts)
        }
}
