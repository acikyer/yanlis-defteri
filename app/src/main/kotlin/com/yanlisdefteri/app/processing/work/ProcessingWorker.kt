package com.yanlisdefteri.app.processing.work

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.yanlisdefteri.app.processing.QueueProgress
import com.yanlisdefteri.app.processing.ensureActiveOrCleanUp
import com.yanlisdefteri.app.processing.notification.ProcessingNotifications
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val TAG = "ProcessingWorker"

private val QueueProgress.hasRemaining: Boolean
    get() = done < total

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
            dependencies.processingLock.withLock { processQueue() }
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
        val queue = dependencies.photoQueue
        if (!queue.hasWork()) return
        val progress = queue.currentProgress()
        if (progress.hasRemaining) enterForeground(progress)
    }

    private suspend fun processQueue() {
        val queue = dependencies.photoQueue
        val notifications = dependencies.notifications
        try {
            coroutineScope {
                val updates =
                    launch {
                        queue.progress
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
        withContext(NonCancellable) { notifications.showResult(queue.closeBatch()) }
        if (dependencies.labelQueue.hasPending()) dependencies.scheduler.startLabeling()
    }

    private suspend fun enterForeground(progress: QueueProgress) {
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
