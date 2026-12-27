package com.yanlisdefteri.app.processing.work

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.WorkInfo
import com.yanlisdefteri.app.processing.VisionOutcome
import com.yanlisdefteri.app.processing.work.ProcessingScheduler.Companion.LABEL_WORK
import com.yanlisdefteri.app.processing.work.ProcessingScheduler.Companion.PROCESSING_WORK
import com.yanlisdefteri.data.db.PhotoState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

private const val SETTLE_MILLIS = 300L

@RunWith(AndroidJUnit4::class)
class ProcessingGateTest {
    private val environment = WorkTestEnvironment()
    private val harness = environment.harness
    private val scheduler = environment.scheduler
    private val gate: ProcessingGate = SchedulerProcessingGate(scheduler, environment.locks)

    private fun states(name: String) = environment.works(name).map { it.state }

    private suspend fun awaitFinished(name: String) =
        environment.awaitWorks(name) { works -> works.isNotEmpty() && works.all { it.state.isFinished } }

    private suspend fun assertSchedulingWorks() {
        val id = harness.add().single()
        scheduler.startProcessing()
        awaitFinished(PROCESSING_WORK)
        assertEquals(PhotoState.DONE, harness.photo(id).state)
    }

    @Test
    fun requestsWhilePausedAreDeferredNotLost() =
        runBlocking<Unit> {
            environment.pendingQuestions()
            val id = harness.add().single()

            val result =
                gate.whilePaused {
                    scheduler.startProcessing()
                    scheduler.startLabeling()
                    scheduler.resume()
                    assertTrue(states(PROCESSING_WORK).isEmpty())
                    assertTrue(states(LABEL_WORK).isEmpty())
                    7
                }

            assertEquals(7, result)
            awaitFinished(PROCESSING_WORK)
            assertEquals(PhotoState.DONE, harness.photo(id).state)
            assertTrue(states(LABEL_WORK).isNotEmpty())
        }

    @Test
    fun pausingCancelsBothWorksAndWaitsForTheUnresponsiveOne() =
        runBlocking<Unit> {
            harness.add()
            val started = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            environment.vision.fallback = VisionOutcome.NotConfigured
            environment.editor.beforeRender = { _, _ ->
                if (!started.isCompleted) {
                    started.complete(Unit)
                    withContext(NonCancellable) { release.await() }
                }
            }
            scheduler.startLabeling()
            scheduler.startProcessing()
            started.await()
            val entered = CompletableDeferred<List<WorkInfo.State>>()

            val pause = launch { gate.whilePaused { entered.complete(states(PROCESSING_WORK) + states(LABEL_WORK)) } }
            delay(SETTLE_MILLIS)

            assertFalse(entered.isCompleted)
            release.complete(Unit)
            pause.join()
            assertEquals(List(2) { WorkInfo.State.CANCELLED }, entered.await())
        }

    @Test
    fun pausingWaitsForTheLabelLockToo() =
        runBlocking<Unit> {
            environment.locks.label.lock()
            val entered = CompletableDeferred<Unit>()

            val pause = launch { gate.whilePaused { entered.complete(Unit) } }
            delay(SETTLE_MILLIS)

            assertFalse(entered.isCompleted)
            environment.locks.label.unlock()
            pause.join()
            assertTrue(entered.isCompleted)
        }

    @Test
    fun failedBlockLiftsTheBarrierAndResumes() =
        runBlocking<Unit> {
            val id = harness.add().single()

            assertThrows(IllegalStateException::class.java) {
                runBlocking { gate.whilePaused<Unit> { error("geri yükleme") } }
            }

            awaitFinished(PROCESSING_WORK)
            assertEquals(PhotoState.DONE, harness.photo(id).state)
            assertFalse(environment.locks.processing.isLocked)
            assertFalse(environment.locks.label.isLocked)
        }

    @Test
    fun cancelledBlockLiftsTheBarrierAndResumes() =
        runBlocking<Unit> {
            val id = harness.add().single()
            val entered = CompletableDeferred<Unit>()
            val pause =
                launch {
                    gate.whilePaused {
                        entered.complete(Unit)
                        CompletableDeferred<Unit>().await()
                    }
                }
            entered.await()

            pause.cancel()
            pause.join()

            awaitFinished(PROCESSING_WORK)
            assertEquals(PhotoState.DONE, harness.photo(id).state)
            assertFalse(environment.locks.processing.isLocked)
        }

    @Test
    fun cancellationBeforeTheLocksStillLiftsTheBarrier() =
        runBlocking<Unit> {
            environment.locks.processing.lock()
            var ran = false
            val pause = launch { gate.whilePaused { ran = true } }
            delay(SETTLE_MILLIS)

            pause.cancel()
            pause.join()
            environment.locks.processing.unlock()

            assertFalse(ran)
            assertSchedulingWorks()
        }

    @Test
    fun concurrentPausesRunOneAfterTheOther() =
        runBlocking<Unit> {
            val id = harness.add().single()
            val firstEntered = CompletableDeferred<Unit>()
            val firstRelease = CompletableDeferred<Unit>()
            val secondEntered = CompletableDeferred<Unit>()
            val secondRelease = CompletableDeferred<Unit>()
            val first =
                launch {
                    gate.whilePaused {
                        firstEntered.complete(Unit)
                        firstRelease.await()
                    }
                }
            firstEntered.await()
            val second =
                launch {
                    gate.whilePaused {
                        secondEntered.complete(Unit)
                        secondRelease.await()
                    }
                }
            delay(SETTLE_MILLIS)
            assertFalse(secondEntered.isCompleted)

            firstRelease.complete(Unit)
            first.join()
            secondEntered.await()
            scheduler.startProcessing()

            assertTrue(states(PROCESSING_WORK).isEmpty())
            secondRelease.complete(Unit)
            second.join()
            awaitFinished(PROCESSING_WORK)
            assertEquals(PhotoState.DONE, harness.photo(id).state)
        }
}
