package com.yanlisdefteri.app.processing.work

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.yanlisdefteri.app.processing.FakeLabelQueue
import com.yanlisdefteri.app.processing.FakePhotoEditor
import com.yanlisdefteri.app.processing.FakePhotoQueue
import com.yanlisdefteri.app.processing.FakeVision
import com.yanlisdefteri.app.processing.LabelRunner
import com.yanlisdefteri.app.processing.QueueRunner
import com.yanlisdefteri.app.processing.notification.ProcessingNotifications
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import org.robolectric.Shadows.shadowOf

/** Sahte portlarla kurulmuş test WorkManager'ı. */
class WorkTestEnvironment(
    val photoQueue: FakePhotoQueue = FakePhotoQueue(),
    val labelQueue: FakeLabelQueue = FakeLabelQueue(),
) {
    val application: Application = ApplicationProvider.getApplicationContext()
    val editor = FakePhotoEditor()
    val vision = FakeVision()
    val notificationManager: NotificationManager = application.getSystemService(NotificationManager::class.java)

    private val lazyDependencies =
        lazy {
            WorkerDependencies(
                photoQueue = photoQueue,
                labelQueue = labelQueue,
                queueRunner = QueueRunner(photoQueue, editor, vision),
                labelRunner = LabelRunner(labelQueue, vision),
                notifications = ProcessingNotifications(application),
                scheduler = ProcessingScheduler(workManager, photoQueue, labelQueue),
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

    fun works(name: String): List<WorkInfo> = workManager.getWorkInfosForUniqueWork(name).get()

    suspend fun awaitWorks(
        name: String,
        condition: (List<WorkInfo>) -> Boolean,
    ): List<WorkInfo> = withTimeout(TIMEOUT_MILLIS) { workManager.getWorkInfosForUniqueWorkFlow(name).first(condition) }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}
