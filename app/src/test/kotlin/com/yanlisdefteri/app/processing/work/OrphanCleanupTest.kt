package com.yanlisdefteri.app.processing.work

import android.app.NotificationManager
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker.Result
import androidx.work.testing.TestListenableWorkerBuilder
import com.yanlisdefteri.app.processing.VisionOutcome
import com.yanlisdefteri.app.processing.leakedTimeout
import com.yanlisdefteri.app.processing.notification.ProcessingNotifications
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.files.StoreFolder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLog
import java.io.File
import java.io.IOException

private const val TWO_HOURS_MILLIS = 2L * 60 * 60 * 1000

@RunWith(AndroidJUnit4::class)
class OrphanCleanupTest {
    private val environment = WorkTestEnvironment()
    private val harness = environment.harness

    private fun processingWorker() =
        TestListenableWorkerBuilder<ProcessingWorker>(environment.application)
            .setWorkerFactory(environment.factory)
            .build()

    private fun resultNotification() =
        shadowOf(environment.application.getSystemService(NotificationManager::class.java))
            .getNotification(ProcessingNotifications.RESULT_ID)

    private fun labelWorks() = environment.works(ProcessingScheduler.LABEL_WORK)

    private fun stored(path: String) = File(environment.application.filesDir, path)

    private fun age(path: String) = check(stored(path).setLastModified(System.currentTimeMillis() - TWO_HOURS_MILLIS))

    private suspend fun addOfflinePhoto() {
        harness.add()
        environment.vision.fallback = VisionOutcome.Offline
    }

    @Test
    fun cleanupRunsOnceAfterTheResultAndLabelingUnderTheProcessingLock() =
        runBlocking<Unit> {
            addOfflinePhoto()
            val calls = mutableListOf<List<Boolean>>()
            environment.removeOrphanFiles = {
                calls += listOf(resultNotification() != null, labelWorks().size == 1, environment.locks.processing.isLocked)
                0
            }

            assertEquals(Result.success(), processingWorker().doWork())

            assertEquals(listOf(listOf(true, true, true)), calls)
        }

    @Test
    fun failedCleanupKeepsSuccessAndLogsOnlyTheType() =
        runBlocking<Unit> {
            val failures = listOf<suspend () -> Exception>({ IOException("/gizli/yol") }, { leakedTimeout() })
            failures.forEach { failure ->
                addOfflinePhoto()
                environment.removeOrphanFiles = { throw failure() }
                ShadowLog.clear()

                assertEquals(Result.success(), processingWorker().doWork())

                val entry = ShadowLog.getLogs().single { it.type == Log.WARN && it.tag == "ProcessingWorker" }
                assertFalse(entry.msg.contains("/gizli/yol"))
                assertNull(entry.throwable)
                assertNotNull(resultNotification())
                assertEquals(1, labelWorks().size)
            }
        }

    @Test
    fun errorFromCleanupIsNotSwallowed() =
        runBlocking<Unit> {
            environment.removeOrphanFiles = { throw StackOverflowError() }

            assertEquals(Result.retry(), processingWorker().doWork())
        }

    @Test
    fun cancellationDuringCleanupIsNotSwallowed() =
        runBlocking<Unit> {
            val entered = CompletableDeferred<Unit>()
            environment.removeOrphanFiles = {
                entered.complete(Unit)
                awaitCancellation()
            }
            var returned = false
            val job =
                launch {
                    processingWorker().doWork()
                    returned = true
                }
            entered.await()

            job.cancel()
            job.join()

            assertFalse(returned)
        }

    @Test
    fun failedQueueWorkSkipsCleanup() =
        runBlocking<Unit> {
            var calls = 0
            environment.removeOrphanFiles = { ++calls }
            harness.queue.onRecover = { error("sıra") }
            assertEquals(Result.retry(), processingWorker().doWork())

            harness.queue.onRecover = {}
            harness.queue.onUnnotified = { error("bildirim") }
            assertEquals(Result.retry(), processingWorker().doWork())

            assertEquals(0, calls)
        }

    @Test
    fun realCleanupRemovesOldOrphansAndKeepsTheWaitingPhoto() =
        runBlocking<Unit> {
            environment.vision.fallback = VisionOutcome.NotConfigured
            harness.add()
            val orphan = harness.data.files.write(StoreFolder.ORIGINALS, "jpg") { it.write(1) }
            val fresh = harness.data.files.write(StoreFolder.ORIGINALS, "jpg") { it.write(1) }
            age(orphan)
            var waiting: String? = null
            var waitingFile = ""
            // Sıra boşaldıktan sonra, temizlikten önce gelen fotoğraf.
            harness.queue.onUnnotified = {
                val id = harness.add().single()
                waiting = id
                waitingFile = harness.photo(id).originalFile
                age(waitingFile)
            }

            assertEquals(Result.success(), processingWorker().doWork())

            assertFalse(stored(orphan).exists())
            assertTrue(stored(fresh).exists())
            assertEquals(PhotoState.QUEUED, harness.photo(checkNotNull(waiting)).state)
            assertTrue(stored(waitingFile).exists())
        }
}
