package com.yanlisdefteri.app.processing.work

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.yanlisdefteri.app.processing.LabelRunResult
import com.yanlisdefteri.app.processing.ensureActiveOrCleanUp
import kotlinx.coroutines.sync.withLock

private const val TAG = "LabelWorker"

class LabelWorker(
    context: Context,
    params: WorkerParameters,
    private val dependencies: WorkerDependencies,
) : CoroutineWorker(context, params) {
    @Suppress("TooGenericExceptionCaught")
    override suspend fun doWork(): Result =
        try {
            val outcome = dependencies.locks.label.withLock { dependencies.labelRunner.run() }
            if (outcome == LabelRunResult.RETRY_LATER) Result.retry() else Result.success()
        } catch (e: Exception) {
            ensureActiveOrCleanUp()
            retryAfter(e)
        } catch (e: Error) {
            retryAfter(e)
        }

    private fun retryAfter(cause: Throwable): Result {
        Log.w(TAG, "Etiketleme tamamlanamadı", cause)
        return Result.retry()
    }
}
