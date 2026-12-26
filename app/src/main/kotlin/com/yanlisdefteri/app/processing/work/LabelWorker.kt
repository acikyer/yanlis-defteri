package com.yanlisdefteri.app.processing.work

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.yanlisdefteri.app.processing.LabelRunResult
import com.yanlisdefteri.app.processing.LabelRunner
import kotlinx.coroutines.CancellationException

private const val TAG = "LabelWorker"

class LabelWorker(
    context: Context,
    params: WorkerParameters,
    private val runner: LabelRunner,
) : CoroutineWorker(context, params) {
    @Suppress("TooGenericExceptionCaught")
    override suspend fun doWork(): Result =
        try {
            if (runner.run() == LabelRunResult.RETRY_LATER) Result.retry() else Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Etiketleme tamamlanamadı", e)
            Result.retry()
        }
}
