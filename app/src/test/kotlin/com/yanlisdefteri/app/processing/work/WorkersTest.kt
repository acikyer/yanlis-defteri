package com.yanlisdefteri.app.processing.work

import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.content.Context
import android.content.pm.ServiceInfo
import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ForegroundInfo
import androidx.work.ForegroundUpdater
import androidx.work.ListenableWorker.Result
import androidx.work.testing.TestListenableWorkerBuilder
import com.google.common.util.concurrent.ListenableFuture
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.processing.BatchResult
import com.yanlisdefteri.app.processing.FakeLabelQueue
import com.yanlisdefteri.app.processing.FakePhotoQueue
import com.yanlisdefteri.app.processing.QueueProgress
import com.yanlisdefteri.app.processing.VisionOutcome
import com.yanlisdefteri.app.processing.leakedTimeout
import com.yanlisdefteri.app.processing.mathLabels
import com.yanlisdefteri.app.processing.notification.ProcessingNotifications
import com.yanlisdefteri.app.processing.photo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.util.UUID

private class RecordingForeground(
    private val refusal: RuntimeException? = null,
) : ForegroundUpdater {
    val infos = mutableListOf<ForegroundInfo>()

    override fun setForegroundAsync(
        context: Context,
        id: UUID,
        foregroundInfo: ForegroundInfo,
    ): ListenableFuture<Void> {
        infos += foregroundInfo
        refusal?.let { throw it }
        return CallbackToFutureAdapter.getFuture { it.set(null) }
    }
}

private const val YIELDS = 50

@RunWith(AndroidJUnit4::class)
class WorkersTest {
    private fun WorkTestEnvironment.processingWorker(foreground: ForegroundUpdater) =
        TestListenableWorkerBuilder<ProcessingWorker>(application)
            .setWorkerFactory(factory)
            .setForegroundUpdater(foreground)
            .build()

    private fun WorkTestEnvironment.labelWorker() =
        TestListenableWorkerBuilder<LabelWorker>(application).setWorkerFactory(factory).build()

    private fun WorkTestEnvironment.posted(id: Int) = shadowOf(notificationManager).getNotification(id)

    @Test
    fun processingRunsInDataSyncForegroundAndReportsTheBatch() =
        runBlocking<Unit> {
            val environment = WorkTestEnvironment(FakePhotoQueue(photo(1)), FakeLabelQueue(1))
            environment.photoQueue.batch = BatchResult(1, 1, 0, 0)
            val foreground = RecordingForeground()

            val result = environment.processingWorker(foreground).doWork()

            assertEquals(Result.success(), result)
            assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC, foreground.infos.single().foregroundServiceType)
            assertEquals(1, environment.photoQueue.closedBatches)
            assertNotNull(environment.posted(ProcessingNotifications.RESULT_ID))
            assertNull(environment.posted(ProcessingNotifications.PROGRESS_ID))
            assertEquals(1, environment.works(ProcessingScheduler.LABEL_WORK).size)
        }

    @Test
    fun progressNotificationFollowsTheQueue() =
        runBlocking<Unit> {
            val environment = WorkTestEnvironment(FakePhotoQueue(photo(1), photo(2)))
            val seen = mutableListOf<String>()
            environment.editor.beforeStandard = {
                kotlinx.coroutines.delay(100)
                val notification = environment.posted(ProcessingNotifications.PROGRESS_ID)
                seen += notification.extras.getCharSequence(android.app.Notification.EXTRA_TEXT).toString()
            }
            environment.vision.fallback = VisionOutcome.NotConfigured

            environment.processingWorker(RecordingForeground()).doWork()

            assertEquals(listOf("0 / 2 bitti", "1 / 2 bitti"), seen)
        }

    @Test
    fun refusedForegroundContinuesAsOrdinaryWork() =
        runBlocking<Unit> {
            val refusals =
                listOf(ForegroundServiceStartNotAllowedException("arka plan"), IllegalStateException("arka plan"))
            refusals.forEach { refusal ->
                val environment = WorkTestEnvironment(FakePhotoQueue(photo(1)))

                val result = environment.processingWorker(RecordingForeground(refusal)).doWork()

                assertEquals(Result.success(), result)
                assertEquals(setOf(1L), environment.photoQueue.completed.keys)
            }
        }

    @Test
    fun emptyQueueSkipsForegroundAndLabelling() =
        runBlocking<Unit> {
            val environment = WorkTestEnvironment()
            val foreground = RecordingForeground()

            environment.processingWorker(foreground).doWork()

            assertTrue(foreground.infos.isEmpty())
            assertNull(environment.posted(ProcessingNotifications.RESULT_ID))
            assertTrue(environment.works(ProcessingScheduler.LABEL_WORK).isEmpty())
        }

    @Test
    fun unexpectedQueueFailureIsRetried() =
        runBlocking<Unit> {
            val environment = WorkTestEnvironment()
            environment.photoQueue.closeFailure = IllegalStateException("veritabanı")

            val result = environment.processingWorker(RecordingForeground()).doWork()

            assertEquals(Result.retry(), result)
        }

    @Test
    fun labelWorkerRetriesOnlyNetworkFailures() =
        runBlocking<Unit> {
            val environment = WorkTestEnvironment(labelQueue = FakeLabelQueue(1))

            environment.vision.labelOutcome = { VisionOutcome.Offline }
            assertEquals(Result.retry(), environment.labelWorker().doWork())

            environment.vision.labelOutcome = { VisionOutcome.Rejected }
            assertEquals(Result.success(), environment.labelWorker().doWork())
        }

    @Test
    fun secondProcessingWorkerWaitsForTheUnresponsiveOne() =
        runBlocking<Unit> {
            val environment = WorkTestEnvironment(FakePhotoQueue(photo(1)))
            val started = CompletableDeferred<Unit>()
            val gate = CompletableDeferred<Unit>()
            environment.vision.fallback = VisionOutcome.NotConfigured
            environment.editor.beforeStandard = {
                if (!started.isCompleted) {
                    started.complete(Unit)
                    withContext(NonCancellable) { gate.await() }
                }
            }
            val first = launch { environment.processingWorker(RecordingForeground()).doWork() }
            started.await()
            first.cancel()

            val second = launch { environment.processingWorker(RecordingForeground()).doWork() }
            repeat(YIELDS) { yield() }
            gate.complete(Unit)
            joinAll(first, second)

            assertEquals(1, environment.photoQueue.events.count { it == "complete 1" })
        }

    @Test
    fun secondLabelWorkerWaitsForTheUnresponsiveOne() =
        runBlocking<Unit> {
            val environment = WorkTestEnvironment(labelQueue = FakeLabelQueue(1))
            val started = CompletableDeferred<Unit>()
            val gate = CompletableDeferred<Unit>()
            environment.vision.labelOutcome = {
                if (!started.isCompleted) {
                    started.complete(Unit)
                    withContext(NonCancellable) { gate.await() }
                }
                VisionOutcome.Success(mathLabels)
            }
            val first = launch { environment.labelWorker().doWork() }
            started.await()
            first.cancel()

            val second = launch { environment.labelWorker().doWork() }
            repeat(YIELDS) { yield() }
            gate.complete(Unit)
            joinAll(first, second)

            assertEquals(listOf("q1.jpg"), environment.vision.labelled)
        }

    @Test
    fun errorsAreRetriedSoAppendedWorkSurvives() =
        runBlocking<Unit> {
            val environment = WorkTestEnvironment(FakePhotoQueue(photo(1)), FakeLabelQueue(1))
            environment.editor.inspection = { throw StackOverflowError() }
            environment.vision.labelOutcome = { throw StackOverflowError() }

            assertEquals(Result.retry(), environment.processingWorker(RecordingForeground()).doWork())
            assertEquals(Result.retry(), environment.labelWorker().doWork())
        }

    @Test
    fun timeoutLeakingToTheWorkerBoundaryIsRetried() =
        runBlocking<Unit> {
            val environment = WorkTestEnvironment(labelQueue = FakeLabelQueue(1))
            environment.photoQueue.onClose = { throw leakedTimeout() }
            environment.labelQueue.onNext = { throw leakedTimeout() }

            assertEquals(Result.retry(), environment.processingWorker(RecordingForeground()).doWork())
            assertEquals(Result.retry(), environment.labelWorker().doWork())
        }

    @Test
    fun runWithoutRemainingWorkShowsNoProgress() =
        runBlocking<Unit> {
            listOf(QueueProgress(0, 0), QueueProgress(3, 3)).forEach { progress ->
                val environment = WorkTestEnvironment()
                environment.photoQueue.progress.value = progress
                var shown: Notification? = null
                environment.photoQueue.onRecover = {
                    yield()
                    shown = environment.posted(ProcessingNotifications.PROGRESS_ID)
                }
                val foreground = RecordingForeground()

                environment.processingWorker(foreground).doWork()

                assertNull("$progress", shown)
                assertTrue(foreground.infos.isEmpty())
            }
        }

    @Test
    fun emptyBatchCountDoesNotEnterForeground() =
        runBlocking<Unit> {
            val environment = WorkTestEnvironment(FakePhotoQueue(photo(1)))
            environment.photoQueue.progress.value = QueueProgress(0, 0)
            val foreground = RecordingForeground()

            environment.processingWorker(foreground).doWork()

            assertTrue(foreground.infos.isEmpty())
        }

    @Test
    fun cancellationDuringCompleteKeepsTheRecordAndTheNextRunReportsIt() =
        runBlocking<Unit> {
            val environment = WorkTestEnvironment(FakePhotoQueue(photo(1)))
            environment.photoQueue.batch = BatchResult(1, 0, 0, 0)
            val entered = CompletableDeferred<Unit>()
            val gate = CompletableDeferred<Unit>()
            environment.photoQueue.onComplete = {
                entered.complete(Unit)
                gate.await()
            }
            val job = launch { environment.processingWorker(RecordingForeground()).doWork() }
            entered.await()

            job.cancel()
            gate.complete(Unit)
            job.join()
            environment.processingWorker(RecordingForeground()).doWork()

            assertEquals(setOf(1L), environment.photoQueue.completed.keys)
            assertTrue(environment.photoQueue.released.isEmpty())
            assertNotNull(environment.posted(ProcessingNotifications.RESULT_ID))
        }

    @Test
    fun cancellationDuringCloseBatchStillReportsTheResult() =
        runBlocking<Unit> {
            val environment = WorkTestEnvironment(FakePhotoQueue(photo(1)))
            environment.photoQueue.batch = BatchResult(1, 0, 0, 0)
            val entered = CompletableDeferred<Unit>()
            val gate = CompletableDeferred<Unit>()
            environment.photoQueue.onClose = {
                entered.complete(Unit)
                gate.await()
            }
            val job = launch { environment.processingWorker(RecordingForeground()).doWork() }
            entered.await()

            job.cancel()
            gate.complete(Unit)
            job.join()

            assertTrue(job.isCancelled)
            assertEquals(1, environment.photoQueue.closedBatches)
            assertTrue(environment.photoQueue.released.isEmpty())
            assertNotNull(environment.posted(ProcessingNotifications.RESULT_ID))
        }

    @Test
    fun applicationConfiguresWorkManagerWithItsDelegatingFactory() {
        val application = WorkTestEnvironment().application as YanlisDefteriApplication

        assertSame(application.workerFactory, application.workManagerConfiguration.workerFactory)
    }
}
