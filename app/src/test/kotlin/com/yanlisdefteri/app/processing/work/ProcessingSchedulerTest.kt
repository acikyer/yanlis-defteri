package com.yanlisdefteri.app.processing.work

import android.annotation.SuppressLint
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.BackoffPolicy
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.testing.WorkManagerTestInitHelper
import com.yanlisdefteri.app.processing.VisionOutcome
import com.yanlisdefteri.app.processing.work.ProcessingScheduler.Companion.LABEL_WORK
import com.yanlisdefteri.app.processing.work.ProcessingScheduler.Companion.PROCESSING_WORK
import com.yanlisdefteri.data.db.PhotoState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ProcessingSchedulerTest {
    private val environment = WorkTestEnvironment()

    @Test
    fun processingRunsWithoutNetworkAndWithoutExpediting() =
        runBlocking<Unit> {
            val id = environment.harness.add().single()

            environment.scheduler.startProcessing()

            val info =
                environment.awaitWorks(PROCESSING_WORK) { works -> works.all { it.state.isFinished } }.single()
            assertEquals(WorkInfo.State.SUCCEEDED, info.state)
            assertEquals(NetworkType.NOT_REQUIRED, info.constraints.requiredNetworkType)
            assertEquals(PhotoState.DONE, environment.harness.photo(id).state)
        }

    @Test
    fun photoAddedWhileRunningGetsAnAppendedRun() =
        runBlocking<Unit> {
            environment.harness.add()
            val started = CompletableDeferred<Unit>()
            val gate = CompletableDeferred<Unit>()
            environment.vision.fallback = VisionOutcome.NotConfigured
            environment.editor.beforeRender = { _, _ ->
                started.complete(Unit)
                gate.await()
            }
            environment.scheduler.startProcessing()
            started.await()

            environment.harness.add()
            environment.scheduler.startProcessing()

            val states = environment.works(PROCESSING_WORK).map { it.state }.toSet()
            assertEquals(setOf(WorkInfo.State.RUNNING, WorkInfo.State.BLOCKED), states)
            gate.complete(Unit)
            val finished = environment.awaitWorks(PROCESSING_WORK) { works -> works.all { it.state.isFinished } }
            assertEquals(List(2) { WorkInfo.State.SUCCEEDED }, finished.map { it.state })
            assertEquals(2, environment.queue.completeCalls.size)
        }

    @Test
    @SuppressLint("RestrictedApi")
    fun labelingWaitsForNetworkWithExponentialBackoff() =
        runBlocking<Unit> {
            environment.scheduler.startLabeling()

            val info = environment.works(LABEL_WORK).single()
            assertEquals(WorkInfo.State.ENQUEUED, info.state)
            assertEquals(NetworkType.CONNECTED, info.constraints.requiredNetworkType)
            val spec = labelRequest().workSpec
            assertEquals(BackoffPolicy.EXPONENTIAL, spec.backoffPolicy)
            assertEquals(30_000L, spec.backoffDelayDuration)
        }

    @Test
    fun waitingLabelWorkIsReplaced() =
        runBlocking<Unit> {
            environment.scheduler.startLabeling()
            val first: UUID = environment.works(LABEL_WORK).single().id

            environment.scheduler.startLabeling()

            assertNotEquals(first, environment.works(LABEL_WORK).single().id)
        }

    @Test
    fun runningLabelWorkIsAppendedTo() =
        runBlocking<Unit> {
            environment.pendingQuestions()
            val gate = CompletableDeferred<Unit>()
            val labelling = CompletableDeferred<Unit>()
            environment.vision.onAnalyze = {
                labelling.complete(Unit)
                gate.await()
            }
            environment.scheduler.startLabeling()
            val first = environment.works(LABEL_WORK).single().id
            WorkManagerTestInitHelper.getTestDriver(environment.application)?.setAllConstraintsMet(first)
            labelling.await()

            environment.scheduler.startLabeling()

            val works = environment.works(LABEL_WORK)
            assertEquals(2, works.size)
            assertEquals(WorkInfo.State.RUNNING, works.single { it.id == first }.state)
            assertEquals(WorkInfo.State.BLOCKED, works.single { it.id != first }.state)
            gate.complete(Unit)
        }

    @Test
    fun resumeSchedulesOnlyWhatIsWaiting() =
        runBlocking<Unit> {
            environment.scheduler.resume()
            assertTrue(environment.works(PROCESSING_WORK).isEmpty())
            assertTrue(environment.works(LABEL_WORK).isEmpty())

            environment.pendingQuestions()
            environment.scheduler.resume()
            assertTrue(environment.works(PROCESSING_WORK).isEmpty())
            assertEquals(1, environment.works(LABEL_WORK).size)

            environment.harness.add()
            environment.scheduler.resume()
            assertEquals(1, environment.works(PROCESSING_WORK).size)
        }

    @Test
    fun startingWhileARetryBacksOffLeavesNothingBlocked() =
        runBlocking<Unit> {
            environment.queue.onUnnotified = { error("veritabanı") }
            environment.scheduler.startProcessing()
            environment.awaitWorks(PROCESSING_WORK) { works ->
                works.single().run { state == WorkInfo.State.ENQUEUED && runAttemptCount > 0 }
            }
            environment.queue.onUnnotified = {}
            val id = environment.harness.add().single()

            environment.scheduler.startProcessing()

            assertTrue(environment.works(PROCESSING_WORK).none { it.state == WorkInfo.State.BLOCKED })
            environment.awaitWorks(PROCESSING_WORK) { works -> works.all { it.state.isFinished } }
            assertEquals(PhotoState.DONE, environment.harness.photo(id).state)
        }

    @Test
    fun resumeKeepsTheExistingLabelWork() =
        runBlocking<Unit> {
            environment.pendingQuestions()
            environment.scheduler.startLabeling()
            val first = environment.works(LABEL_WORK).single().id

            environment.scheduler.resume()

            assertEquals(first, environment.works(LABEL_WORK).single().id)
        }
}
