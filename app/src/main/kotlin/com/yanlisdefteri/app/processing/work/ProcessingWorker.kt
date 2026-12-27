package com.yanlisdefteri.app.processing.work

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.yanlisdefteri.app.processing.ensureActiveOrCleanUp
import com.yanlisdefteri.app.processing.notification.BatchSummary
import com.yanlisdefteri.app.processing.notification.ProcessingNotifications
import com.yanlisdefteri.data.db.BatchProgress
import com.yanlisdefteri.data.db.QuestionStatus
import com.yanlisdefteri.data.db.TagState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val TAG = "ProcessingWorker"

private val BatchProgress.hasRemaining: Boolean
    get() = finishedAt == null && finished < total

class ProcessingWorker(
    context: Context,
    params: WorkerParameters,
    private val dependencies: WorkerDependencies,
) : CoroutineWorker(context, params) {
    // Başarısız sonuç arkaya eklenen işi de düşürür; bu yüzden beklenmeyen hatada yeniden denenir.
    @Suppress("TooGenericExceptionCaught")
    override suspend fun doWork(): Result =
        try {
            announceForeground()
            dependencies.locks.processing.withLock { processQueue() }
            Result.success()
        } catch (e: Exception) {
            ensureActiveOrCleanUp()
            retryAfter(e)
        } catch (e: Error) {
            retryAfter(e)
        }

    private fun retryAfter(cause: Throwable): Result {
        Log.w(TAG, "Fotoğraf sırası tamamlanamadı", cause)
        return Result.retry()
    }

    private suspend fun announceForeground() {
        val progress = dependencies.batches.observeCurrent().first()
        if (progress != null && progress.hasRemaining) enterForeground(progress)
    }

    private suspend fun processQueue() {
        val notifications = dependencies.notifications
        try {
            coroutineScope {
                val updates =
                    launch {
                        dependencies.batches
                            .observeCurrent()
                            .filterNotNull()
                            .filter { it.hasRemaining }
                            .distinctUntilChanged()
                            .collect(notifications::showProgress)
                    }
                dependencies.queueRunner.run()
                updates.cancelAndJoin()
            }
        } finally {
            notifications.clearProgress()
        }
        // Parti kapandıktan sonra iptal gelirse sonuç bildirimi kaybolmasın.
        withContext(NonCancellable) { reportResults() }
        if (dependencies.questions.hasPending()) dependencies.scheduler.startLabeling()
        removeOrphans()
    }

    // İletide dosya yolu olabildiği için yalnız hatanın türü yazılır.
    @Suppress("TooGenericExceptionCaught")
    private suspend fun removeOrphans() {
        try {
            dependencies.removeOrphanFiles()
        } catch (e: Exception) {
            ensureActiveOrCleanUp()
            Log.w(TAG, "Sahipsiz dosyalar temizlenemedi: ${e.javaClass.simpleName}")
        }
    }

    /** Bildirilmemiş partilerin toplamı tek bildirim olur. */
    private suspend fun reportResults() {
        val batches = dependencies.batches.unnotified()
        if (batches.isEmpty()) return
        val unlabelled =
            batches.sumOf { batch ->
                dependencies.questions
                    .observeBatch(batch.batchId)
                    .first()
                    .count { it.status == QuestionStatus.SAVED && it.tagState == TagState.PENDING }
            }
        dependencies.notifications.showResult(
            BatchSummary(
                readyQuestions = batches.sumOf { it.questions },
                savedWithoutLabels = unlabelled,
                retakePhotos = batches.sumOf { it.retake },
                failedPhotos = batches.sumOf { it.failed },
            ),
        )
        batches.forEach { dependencies.batches.markNotified(it.batchId) }
    }

    private suspend fun enterForeground(progress: BatchProgress) {
        val notification = dependencies.notifications.progressNotification(progress)
        val type =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        try {
            setForeground(ForegroundInfo(ProcessingNotifications.PROGRESS_ID, notification, type))
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Ön plana geçilemedi, normal iş olarak sürüyor", e)
        }
    }
}
