package com.yanlisdefteri.app.processing.work

import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.yanlisdefteri.app.processing.LabelQueue
import com.yanlisdefteri.app.processing.PhotoQueue
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

private const val LABEL_BACKOFF_SECONDS = 30L

internal fun labelRequest(): OneTimeWorkRequest =
    OneTimeWorkRequestBuilder<LabelWorker>()
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, LABEL_BACKOFF_SECONDS, TimeUnit.SECONDS)
        .build()

class ProcessingScheduler(
    private val workManager: WorkManager,
    private val photoQueue: PhotoQueue,
    private val labelQueue: LabelQueue,
) {
    /** Koşan iş biterken eklenen fotoğraf kaybolmasın diye arkasına yeni iş eklenir. */
    fun startProcessing() {
        workManager.enqueueUniqueWork(
            PROCESSING_WORK,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            OneTimeWorkRequestBuilder<ProcessingWorker>().build(),
        )
    }

    suspend fun startLabeling() {
        val running =
            workManager
                .getWorkInfosForUniqueWorkFlow(LABEL_WORK)
                .first()
                .any { it.state == WorkInfo.State.RUNNING }
        // Geri çekilmede bekleyen iş değiştirilir ki yeni soru uzun süre beklemesin.
        val policy = if (running) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.REPLACE
        workManager.enqueueUniqueWork(LABEL_WORK, policy, labelRequest())
    }

    suspend fun resume() {
        if (photoQueue.hasWork()) startProcessing()
        if (labelQueue.hasPending()) startLabeling()
    }

    companion object {
        const val PROCESSING_WORK = "photo-processing"
        const val LABEL_WORK = "question-labels"
    }
}
