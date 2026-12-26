package com.yanlisdefteri.app.processing.work

import android.app.ForegroundServiceStartNotAllowedException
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
import com.yanlisdefteri.app.processing.VisionOutcome
import com.yanlisdefteri.app.processing.notification.ProcessingNotifications
import com.yanlisdefteri.app.processing.photo
import kotlinx.coroutines.runBlocking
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
    fun applicationConfiguresWorkManagerWithItsDelegatingFactory() {
        val application = WorkTestEnvironment().application as YanlisDefteriApplication

        assertSame(application.workerFactory, application.workManagerConfiguration.workerFactory)
    }
}
