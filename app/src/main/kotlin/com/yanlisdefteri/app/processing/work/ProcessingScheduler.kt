package com.yanlisdefteri.app.processing.work

import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.yanlisdefteri.data.question.TagQueue
import com.yanlisdefteri.data.queue.BatchStatus
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

private const val LABEL_BACKOFF_SECONDS = 30L

internal fun labelRequest(): OneTimeWorkRequest =
    OneTimeWorkRequestBuilder<LabelWorker>()
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, LABEL_BACKOFF_SECONDS, TimeUnit.SECONDS)
        .build()

/** Bitmemiş parti, sırada ya da yarım kalmış fotoğraf demektir. */
internal suspend fun BatchStatus.hasWork(): Boolean = observeCurrent().first()?.let { it.finishedAt == null } ?: false

internal suspend fun TagQueue.hasPending(): Boolean = observePendingTags().first().isNotEmpty()

class ProcessingScheduler(
    workManagerProvider: () -> WorkManager,
    private val batches: BatchStatus,
    private val tags: TagQueue,
) {
    // Yapacak iş yoksa WorkManager hiç kurulmaz.
    private val workManager by lazy(workManagerProvider)
    private val barrier = Any()
    private var pauses = 0

    /** Koşan iş biterken eklenen fotoğraf kaybolmasın diye arkasına yeni iş eklenir. */
    fun startProcessing() {
        enqueue(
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
        enqueue(LABEL_WORK, policy, labelRequest())
    }

    suspend fun resume() {
        if (batches.hasWork()) startProcessing()
        if (tags.hasPending()) startLabeling()
    }

    internal fun raiseBarrier() {
        synchronized(barrier) { pauses++ }
    }

    internal fun lowerBarrier() {
        synchronized(barrier) { pauses-- }
    }

    internal fun cancelAll() {
        workManager.cancelUniqueWork(PROCESSING_WORK)
        workManager.cancelUniqueWork(LABEL_WORK)
    }

    // Ertelenen istek veritabanında bekleyen iş olarak durur; engel kalkınca resume bulur.
    private fun enqueue(
        name: String,
        policy: ExistingWorkPolicy,
        request: OneTimeWorkRequest,
    ) {
        synchronized(barrier) { if (pauses == 0) workManager.enqueueUniqueWork(name, policy, request) }
    }

    companion object {
        const val PROCESSING_WORK = "photo-processing"
        const val LABEL_WORK = "question-labels"
    }
}
