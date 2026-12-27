package com.yanlisdefteri.app.processing.work

import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.content.Context
import android.content.pm.ServiceInfo
import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.DelegatingWorkerFactory
import androidx.work.ForegroundInfo
import androidx.work.ForegroundUpdater
import androidx.work.ListenableWorker.Result
import androidx.work.testing.TestListenableWorkerBuilder
import com.google.common.util.concurrent.ListenableFuture
import com.yanlisdefteri.app.processing.VisionOutcome
import com.yanlisdefteri.app.processing.aiQuestion
import com.yanlisdefteri.app.processing.analysis
import com.yanlisdefteri.app.processing.box
import com.yanlisdefteri.app.processing.leakedTimeout
import com.yanlisdefteri.app.processing.notification.ProcessingNotifications
import com.yanlisdefteri.core.model.RetakeReason
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.db.TagState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

private const val SETTLE_MILLIS = 300L

private const val LABELS_LATER = "1 soru doğrudan deftere eklendi; ders ve konusu internet gelince dolar."

@RunWith(AndroidJUnit4::class)
class WorkersTest {
    private val environment = WorkTestEnvironment()
    private val harness = environment.harness

    private fun processingWorker(foreground: ForegroundUpdater = RecordingForeground()) =
        TestListenableWorkerBuilder<ProcessingWorker>(environment.application)
            .setWorkerFactory(environment.factory)
            .setForegroundUpdater(foreground)
            .build()

    private fun labelWorker() =
        TestListenableWorkerBuilder<LabelWorker>(environment.application).setWorkerFactory(environment.factory).build()

    private fun posted(id: Int): Notification? = shadowOf(environment.notificationManager).getNotification(id)

    private fun Notification.title() = extras.getCharSequence(Notification.EXTRA_TITLE).toString()

    private fun Notification.text() = extras.getCharSequence(Notification.EXTRA_TEXT).toString()

    @Test
    fun processingRunsInDataSyncForegroundAndReportsTheBatch() =
        runBlocking<Unit> {
            harness.add()
            environment.vision.fallback = VisionOutcome.Offline
            val foreground = RecordingForeground()

            val result = processingWorker(foreground).doWork()

            assertEquals(Result.success(), result)
            assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC, foreground.infos.single().foregroundServiceType)
            assertEquals("1 soru hazır", posted(ProcessingNotifications.RESULT_ID)?.title())
            assertEquals(LABELS_LATER, posted(ProcessingNotifications.RESULT_ID)?.text())
            assertNull(posted(ProcessingNotifications.PROGRESS_ID))
            assertTrue(harness.queue.unnotified().isEmpty())
            assertEquals(1, environment.works(ProcessingScheduler.LABEL_WORK).size)
        }

    @Test
    fun onlyQuestionsAlreadyInTheNotebookAreReportedAsAwaitingLabels() =
        runBlocking<Unit> {
            harness.add(2, regions = listOf(box(0.0, 0.0, 1.0, 0.5)))
            environment.vision.analyses += analysis(aiQuestion(box = box(0.0, 0.4, 1.0, 1.0)))
            environment.vision.analyses += VisionOutcome.Offline

            processingWorker(RecordingForeground()).doWork()

            assertEquals(listOf(TagState.PENDING, TagState.PENDING), harness.questions().map { it.tagState })
            assertEquals("2 soru hazır", posted(ProcessingNotifications.RESULT_ID)?.title())
            assertEquals(LABELS_LATER, posted(ProcessingNotifications.RESULT_ID)?.text())
        }

    @Test
    fun unmatchedDraftsAreLabelledLaterButNotReportedAsSaved() =
        runBlocking<Unit> {
            harness.add(regions = listOf(box(0.0, 0.0, 1.0, 0.5)))
            environment.vision.fallback = analysis(aiQuestion(box = box(0.0, 0.4, 1.0, 1.0)))

            processingWorker(RecordingForeground()).doWork()

            assertEquals("1 soru hazır", posted(ProcessingNotifications.RESULT_ID)?.title())
            assertNull(posted(ProcessingNotifications.RESULT_ID)?.extras?.getCharSequence(Notification.EXTRA_TEXT))
            assertEquals(1, environment.works(ProcessingScheduler.LABEL_WORK).size)
        }

    @Test
    fun severalUnreportedBatchesBecomeOneNotification() =
        runBlocking<Unit> {
            environment.vision.fallback = VisionOutcome.NotConfigured
            harness.add()
            harness.run()
            val (retake, failed) = harness.add(2)
            environment.editor.inspection = {
                if (it.id == retake) {
                    RetakeReason.Blurry
                } else if (it.id == failed) {
                    error("bozuk")
                } else {
                    null
                }
            }
            assertEquals(1, harness.queue.unnotified().size)

            processingWorker().doWork()

            val notification = posted(ProcessingNotifications.RESULT_ID)
            assertEquals("1 soru hazır", notification?.title())
            assertEquals("1 fotoğrafı yeniden çekmen gerekiyor. 1 fotoğraf işlenemedi.", notification?.text())
            assertTrue(harness.queue.unnotified().isEmpty())
        }

    @Test
    fun progressNotificationFollowsTheQueue() =
        runBlocking<Unit> {
            harness.add(2)
            val seen = mutableListOf<String?>()
            environment.editor.beforeRender = { _, _ ->
                delay(SETTLE_MILLIS)
                seen += posted(ProcessingNotifications.PROGRESS_ID)?.text()
            }
            environment.vision.fallback = VisionOutcome.NotConfigured

            processingWorker().doWork()

            assertEquals(listOf("0 / 2 bitti", "1 / 2 bitti"), seen)
        }

    @Test
    fun refusedForegroundContinuesAsOrdinaryWork() =
        runBlocking<Unit> {
            val refusals =
                listOf(ForegroundServiceStartNotAllowedException("arka plan"), IllegalStateException("arka plan"))
            refusals.forEach { refusal ->
                val id = harness.add().single()

                val result = processingWorker(RecordingForeground(refusal)).doWork()

                assertEquals(Result.success(), result)
                assertEquals(PhotoState.DONE, harness.photo(id).state)
            }
        }

    @Test
    fun runWithoutRemainingWorkShowsNoProgressAndNoResult() =
        runBlocking<Unit> {
            var shown: Notification? = null
            harness.queue.onRecover = {
                delay(SETTLE_MILLIS)
                shown = posted(ProcessingNotifications.PROGRESS_ID)
            }
            val foreground = RecordingForeground()

            processingWorker(foreground).doWork()

            assertNull(shown)
            assertNull(posted(ProcessingNotifications.RESULT_ID))
            assertTrue(environment.works(ProcessingScheduler.LABEL_WORK).isEmpty())

            environment.vision.fallback = VisionOutcome.NotConfigured
            harness.add()
            harness.run()
            processingWorker(foreground).doWork()

            assertNull(shown)
            assertTrue(foreground.infos.isEmpty())
        }

    @Test
    fun unexpectedQueueFailureIsRetried() =
        runBlocking<Unit> {
            harness.queue.onUnnotified = { error("veritabanı") }

            assertEquals(Result.retry(), processingWorker().doWork())
        }

    @Test
    fun labelWorkerRetriesOnlyNetworkFailures() =
        runBlocking<Unit> {
            environment.pendingQuestions()

            environment.vision.fallback = VisionOutcome.Offline
            assertEquals(Result.retry(), labelWorker().doWork())

            environment.vision.fallback = VisionOutcome.Rejected
            assertEquals(Result.success(), labelWorker().doWork())
        }

    @Test
    fun secondProcessingWorkerWaitsForTheUnresponsiveOne() =
        runBlocking<Unit> {
            harness.add()
            val started = CompletableDeferred<Unit>()
            val gate = CompletableDeferred<Unit>()
            environment.vision.fallback = VisionOutcome.NotConfigured
            environment.editor.beforeRender = { _, _ ->
                if (!started.isCompleted) {
                    started.complete(Unit)
                    withContext(NonCancellable) { gate.await() }
                }
            }
            val first = launch { processingWorker().doWork() }
            started.await()
            first.cancel()

            val second = launch { processingWorker().doWork() }
            delay(SETTLE_MILLIS)
            assertEquals(1, environment.editor.opened.size)
            gate.complete(Unit)
            joinAll(first, second)

            assertEquals(1, harness.queue.completeCalls.size)
        }

    @Test
    fun secondLabelWorkerWaitsForTheUnresponsiveOne() =
        runBlocking<Unit> {
            environment.pendingQuestions()
            environment.vision.analyzeCalls = 0
            val started = CompletableDeferred<Unit>()
            val gate = CompletableDeferred<Unit>()
            environment.vision.onAnalyze = {
                if (!started.isCompleted) {
                    started.complete(Unit)
                    withContext(NonCancellable) { gate.await() }
                }
            }
            val first = launch { labelWorker().doWork() }
            started.await()
            first.cancel()

            val second = launch { labelWorker().doWork() }
            delay(SETTLE_MILLIS)
            assertEquals(1, environment.vision.analyzeCalls)
            gate.complete(Unit)
            joinAll(first, second)
        }

    @Test
    fun errorsAreRetriedSoAppendedWorkSurvives() =
        runBlocking<Unit> {
            environment.pendingQuestions()
            harness.add()
            environment.editor.inspection = { throw StackOverflowError() }
            environment.labelImage = { throw StackOverflowError() }

            assertEquals(Result.retry(), processingWorker().doWork())
            assertEquals(Result.retry(), labelWorker().doWork())
        }

    @Test
    fun timeoutLeakingToTheWorkerBoundaryIsRetried() =
        runBlocking<Unit> {
            harness.queue.onUnnotified = { throw leakedTimeout() }

            assertEquals(Result.retry(), processingWorker().doWork())
        }

    @Test
    fun cancellationDuringCompleteKeepsTheRecordAndTheNextRunReportsIt() =
        runBlocking<Unit> {
            val id = harness.add().single()
            val entered = CompletableDeferred<Unit>()
            val gate = CompletableDeferred<Unit>()
            harness.queue.onComplete = {
                entered.complete(Unit)
                gate.await()
            }
            val job = launch { processingWorker().doWork() }
            entered.await()

            job.cancel()
            gate.complete(Unit)
            job.join()
            processingWorker().doWork()

            assertEquals(PhotoState.DONE, harness.photo(id).state)
            assertEquals(2, harness.storedFiles().size)
            assertNotNull(posted(ProcessingNotifications.RESULT_ID))
        }

    @Test
    fun cancellationWhileReportingStillReportsTheResult() =
        runBlocking<Unit> {
            harness.add()
            val entered = CompletableDeferred<Unit>()
            val gate = CompletableDeferred<Unit>()
            harness.queue.onUnnotified = {
                entered.complete(Unit)
                gate.await()
            }
            val job = launch { processingWorker().doWork() }
            entered.await()

            job.cancel()
            gate.complete(Unit)
            job.join()

            assertTrue(job.isCancelled)
            assertNotNull(posted(ProcessingNotifications.RESULT_ID))
        }

    @Test
    fun applicationConfiguresWorkManagerWithTheProcessingFactory() {
        val factory = environment.application.workManagerConfiguration.workerFactory

        assertTrue(factory is DelegatingWorkerFactory)
    }
}
