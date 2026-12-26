package com.yanlisdefteri.app.processing.work

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import com.yanlisdefteri.app.processing.LabelRunner
import com.yanlisdefteri.app.processing.QueueRunner
import com.yanlisdefteri.app.processing.notification.ProcessingNotifications
import com.yanlisdefteri.data.question.QuestionRepository
import com.yanlisdefteri.data.queue.BatchStatus
import kotlinx.coroutines.sync.Mutex

data class WorkerDependencies(
    val batches: BatchStatus,
    val questions: QuestionRepository,
    val queueRunner: QueueRunner,
    val labelRunner: LabelRunner,
    val notifications: ProcessingNotifications,
    val scheduler: ProcessingScheduler,
) {
    // Durdurulan işin iptale yanıt vermeyen çağrısı sürerken yenisi aynı kayıtları almasın.
    val processingLock = Mutex()
    val labelLock = Mutex()
}

/** Bağımlılıklar ilk işte kurulur; zamanlayıcı WorkManager hazır olmadan oluşturulamaz. */
class ProcessingWorkerFactory(
    private val dependencies: Lazy<WorkerDependencies>,
) : WorkerFactory() {
    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters,
    ): ListenableWorker? =
        when (workerClassName) {
            ProcessingWorker::class.java.name -> ProcessingWorker(appContext, workerParameters, dependencies.value)
            LabelWorker::class.java.name -> LabelWorker(appContext, workerParameters, dependencies.value)
            else -> null
        }
}
