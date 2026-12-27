package com.yanlisdefteri.app.e2e

import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.processing.work.ProcessingScheduler.Companion.PROCESSING_WORK
import com.yanlisdefteri.app.testing.IdleWorkerFactory
import com.yanlisdefteri.app.testing.PermissionAnswers
import com.yanlisdefteri.app.testing.initQuietWorkManager
import com.yanlisdefteri.data.db.PhotoEntity
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.queue.NewPhoto
import com.yanlisdefteri.data.queue.PhotoProcessing
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before

internal const val WORKING = "Fotoğraflar işleniyor"

/** Sırası olan akışlar; arka plan işi sıraya girer ama koşmaz. */
abstract class QueueE2eBase : AppE2eTest() {
    protected val application: YanlisDefteriApplication = ApplicationProvider.getApplicationContext()

    @Before
    fun prepare() {
        initQuietWorkManager(application, IdleWorkerFactory)
        PermissionAnswers.allowNotifications()
    }

    protected fun photos(): List<PhotoEntity> =
        runBlocking {
            val batch = checkNotNull(app.data.photoQueue.observeCurrent().first()) { "Sırada parti yok" }
            app.data.photoQueue
                .observePhotos(batch.batchId)
                .first()
        }

    protected fun pendingWork(): List<WorkInfo> =
        WorkManager
            .getInstance(application)
            .getWorkInfosForUniqueWork(PROCESSING_WORK)
            .get()
            .filterNot { it.state.isFinished }

    protected fun seedPhotos(count: Int): List<String> =
        runBlocking {
            val files = List(count) { number -> app.data.files.write(StoreFolder.ORIGINALS, "jpg") { it.write(number) } }
            app.data.photoQueue.enqueue(files.map { NewPhoto(it, PhotoSource.CAMERA) })
        }

    /** Sıranın başındaki fotoğrafın bütün deneme hakkını bitirir. */
    protected fun failNext(photoId: String) =
        runBlocking {
            repeat(PhotoProcessing.MAX_ATTEMPTS) {
                assertEquals(photoId, app.data.photoQueue.claimNext()?.id)
                app.data.photoQueue.fail(photoId)
            }
        }

    protected fun openQueue(total: Int) {
        launch()
        click("$total fotoğraf işleniyor")
        shown(WORKING)
    }
}
