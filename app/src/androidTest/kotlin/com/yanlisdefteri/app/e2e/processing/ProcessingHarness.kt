package com.yanlisdefteri.app.e2e.processing

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.net.Uri
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.processing.notification.ProcessingNotifications
import com.yanlisdefteri.app.processing.work.ProcessingScheduler
import com.yanlisdefteri.app.testing.ai.FakeAiServer
import com.yanlisdefteri.data.db.PhotoEntity
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.db.QuestionStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.rules.ExternalResource
import java.io.File

private const val TIMEOUT_MILLIS = 180_000L
private const val POLL_MILLIS = 200L
private val finishedStates = setOf(PhotoState.DONE, PhotoState.RETAKE, PhotoState.FAILED)

/** Gerçek uygulama kabı üzerinde fotoğraf verme, bekleme ve okuma yardımcıları. */
class ProcessingHarness : ExternalResource() {
    val application: YanlisDefteriApplication = ApplicationProvider.getApplicationContext()
    val data = application.container.data
    val processing = application.container.processing
    val notifications: NotificationManager = application.getSystemService(NotificationManager::class.java)
    val pages = ProcessingPages(File(application.cacheDir, "e2e-pages"))

    override fun before() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            InstrumentationRegistry
                .getInstrumentation()
                .uiAutomation
                .grantRuntimePermission(application.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        notifications.cancelAll()
    }

    override fun after() {
        val manager = WorkManager.getInstance(application)
        manager.cancelUniqueWork(ProcessingScheduler.PROCESSING_WORK).result.get()
        manager.cancelUniqueWork(ProcessingScheduler.LABEL_WORK).result.get()
        runBlocking {
            data.questions.delete(questions().map { it.id })
            data.settings.setConnection("", "")
        }
        pages.delete()
        notifications.cancelAll()
    }

    suspend fun connect(server: FakeAiServer) {
        data.settings.setApiKey(FakeAiServer.KEY)
        data.settings.setConnection(server.baseUrl, FakeAiServer.MODEL)
    }

    suspend fun import(files: List<File>): List<String> {
        val summary = processing.importService.importImages(files.map(Uri::fromFile), null, PhotoSource.GALLERY)
        check(summary.photoIds.size == files.size) { "Alınan fotoğraf: ${summary.photoIds.size}/${files.size}" }
        return summary.photoIds
    }

    suspend fun process(vararg files: File): List<String> = import(files.toList()).also { awaitProcessed(it) }

    /** Fotoğraflar sonuca bağlanana ve sıra işi (bildirim, temizlik dahil) bitene dek bekler. */
    suspend fun awaitProcessed(ids: List<String>) {
        await("${ids.size} fotoğrafın işlenmesi") {
            photos().filter { it.id in ids && it.state in finishedStates }.size == ids.size &&
                works(ProcessingScheduler.PROCESSING_WORK).all { it.state.isFinished }
        }
    }

    /** Son partinin fotoğrafları, sıra düzeninde. */
    suspend fun photos(): List<PhotoEntity> {
        val batch = data.photoQueue.observeCurrent().first() ?: return emptyList()
        return data.photoQueue.observePhotos(batch.batchId).first()
    }

    suspend fun photo(id: String): PhotoEntity = photos().single { it.id == id }

    suspend fun questions(): List<QuestionEntity> =
        data.questions.observeByStatus(QuestionStatus.DRAFT).first() +
            data.questions.observeByStatus(QuestionStatus.SAVED).first()

    suspend fun works(name: String): List<WorkInfo> =
        WorkManager.getInstance(application).getWorkInfosForUniqueWorkFlow(name).first()

    fun resultNotificationTitle(): String? =
        notifications.activeNotifications
            .firstOrNull { it.id == ProcessingNotifications.RESULT_ID }
            ?.notification
            ?.extras
            ?.getCharSequence(Notification.EXTRA_TITLE)
            ?.toString()

    suspend fun await(
        what: String,
        timeoutMillis: Long = TIMEOUT_MILLIS,
        condition: suspend () -> Boolean,
    ) {
        val met =
            withTimeoutOrNull(timeoutMillis) {
                while (!condition()) delay(POLL_MILLIS)
                true
            }
        check(met == true) { "Zaman aşımı: $what" }
    }
}
