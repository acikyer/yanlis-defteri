package com.yanlisdefteri.app.processing.work

import android.Manifest
import android.app.NotificationManager
import android.util.Log
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.yanlisdefteri.app.processing.Harness
import com.yanlisdefteri.app.processing.LabelRunner
import com.yanlisdefteri.app.processing.MemoryLabelCursor
import com.yanlisdefteri.app.processing.QueueRunner
import com.yanlisdefteri.app.processing.VisionOutcome
import com.yanlisdefteri.app.processing.analysis
import com.yanlisdefteri.app.processing.notification.ProcessingNotifications
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import org.robolectric.Shadows.shadowOf

/** Gerçek veri katmanı, sahte görüntü ve yapay zekâ ile kurulmuş test WorkManager'ı. */
class WorkTestEnvironment(
    val harness: Harness = Harness(),
) {
    val application = harness.application
    val editor = harness.editor
    val vision = harness.vision
    val queue = harness.queue
    val notificationManager: NotificationManager = application.getSystemService(NotificationManager::class.java)
    val locks = WorkerLocks()
    var labelImage: suspend () -> ByteArray? = { byteArrayOf(1) }
    var removeOrphanFiles: suspend () -> Int = { harness.data.removeOrphanFiles() }

    private val lazyDependencies =
        lazy {
            WorkerDependencies(
                batches = queue,
                questions = harness.data.questions,
                queueRunner = QueueRunner(harness.steps()),
                labelRunner =
                    LabelRunner(harness.data.questions, vision, MemoryLabelCursor(), harness.problems) { labelImage() },
                notifications = ProcessingNotifications(application),
                scheduler = ProcessingScheduler({ workManager }, queue, harness.data.questions),
                removeOrphanFiles = { removeOrphanFiles() },
                locks = locks,
            )
        }
    val factory = ProcessingWorkerFactory(lazyDependencies)
    val workManager: WorkManager
    val scheduler: ProcessingScheduler
        get() = lazyDependencies.value.scheduler

    init {
        shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val configuration =
            Configuration
                .Builder()
                .setMinimumLoggingLevel(Log.ERROR)
                .setExecutor(SynchronousExecutor())
                .setWorkerFactory(factory)
                .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(application, configuration)
        workManager = WorkManager.getInstance(application)
    }

    /** Etiket bekleyen (çevrimdışı kaydedilmiş) sorular üretir. */
    suspend fun pendingQuestions(count: Int = 1) {
        vision.fallback = VisionOutcome.Offline
        harness.add(count)
        harness.run()
        vision.fallback = analysis()
    }

    fun works(name: String): List<WorkInfo> = workManager.getWorkInfosForUniqueWork(name).get()

    suspend fun awaitWorks(
        name: String,
        condition: (List<WorkInfo>) -> Boolean,
    ): List<WorkInfo> = withTimeout(TIMEOUT_MILLIS) { workManager.getWorkInfosForUniqueWorkFlow(name).first(condition) }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}
