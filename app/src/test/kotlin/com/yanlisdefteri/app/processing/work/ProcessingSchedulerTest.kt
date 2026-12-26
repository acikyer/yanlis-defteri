package com.yanlisdefteri.app.processing.work

import android.annotation.SuppressLint
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.BackoffPolicy
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.testing.WorkManagerTestInitHelper
import com.yanlisdefteri.app.processing.FakeLabelQueue
import com.yanlisdefteri.app.processing.FakePhotoQueue
import com.yanlisdefteri.app.processing.VisionOutcome
import com.yanlisdefteri.app.processing.photo
import com.yanlisdefteri.app.processing.work.ProcessingScheduler.Companion.LABEL_WORK
import com.yanlisdefteri.app.processing.work.ProcessingScheduler.Companion.PROCESSING_WORK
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
    @Test
    fun processingRunsWithoutNetworkAndWithoutExpediting() =
        runBlocking<Unit> {
            val environment = WorkTestEnvironment(FakePhotoQueue(photo(1)))

            environment.scheduler.startProcessing()

            val info =
                environment.awaitWorks(PROCESSING_WORK) { works -> works.all { it.state.isFinished } }.single()
            assertEquals(WorkInfo.State.SUCCEEDED, info.state)
            assertEquals(NetworkType.NOT_REQUIRED, info.constraints.requiredNetworkType)
            assertEquals(setOf(1L), environment.photoQueue.completed.keys)
        }

    @Test
    fun photoAddedWhileRunningGetsAnAppendedRun() =
        runBlocking<Unit> {
            val environment = WorkTestEnvironment(FakePhotoQueue(photo(1)))
            val started = CompletableDeferred<Unit>()
            val gate = CompletableDeferred<Unit>()
            environment.vision.fallback = VisionOutcome.NotConfigured
            environment.editor.beforeStandard = {
                started.complete(Unit)
                gate.await()
            }
            environment.scheduler.startProcessing()
            started.await()

            environment.photoQueue.add(photo(2))
            environment.scheduler.startProcessing()

            val states = environment.works(PROCESSING_WORK).map { it.state }.toSet()
            assertEquals(setOf(WorkInfo.State.RUNNING, WorkInfo.State.BLOCKED), states)
            gate.complete(Unit)
            val finished = environment.awaitWorks(PROCESSING_WORK) { works -> works.all { it.state.isFinished } }
            assertEquals(List(2) { WorkInfo.State.SUCCEEDED }, finished.map { it.state })
            assertEquals(setOf(1L, 2L), environment.photoQueue.completed.keys)
        }

    @Test
    @SuppressLint("RestrictedApi")
    fun labelingWaitsForNetworkWithExponentialBackoff() =
        runBlocking<Unit> {
            val environment = WorkTestEnvironment(labelQueue = FakeLabelQueue(1))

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
            val environment = WorkTestEnvironment(labelQueue = FakeLabelQueue(1))
            environment.scheduler.startLabeling()
            val first: UUID = environment.works(LABEL_WORK).single().id

            environment.scheduler.startLabeling()

            assertNotEquals(first, environment.works(LABEL_WORK).single().id)
        }

    @Test
    fun runningLabelWorkIsAppendedTo() =
        runBlocking<Unit> {
            val environment = WorkTestEnvironment(labelQueue = FakeLabelQueue(1))
            val gate = CompletableDeferred<Unit>()
            val labelling = CompletableDeferred<Unit>()
            environment.vision.labelOutcome = {
                labelling.complete(Unit)
                gate.await()
                VisionOutcome.NotConfigured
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
            val idle = WorkTestEnvironment()
            idle.scheduler.resume()
            assertTrue(idle.works(PROCESSING_WORK).isEmpty())
            assertTrue(idle.works(LABEL_WORK).isEmpty())

            val busy = WorkTestEnvironment(FakePhotoQueue(photo(1)), FakeLabelQueue(1))
            busy.scheduler.resume()

            assertEquals(1, busy.works(PROCESSING_WORK).size)
            assertEquals(1, busy.works(LABEL_WORK).size)
        }
}
