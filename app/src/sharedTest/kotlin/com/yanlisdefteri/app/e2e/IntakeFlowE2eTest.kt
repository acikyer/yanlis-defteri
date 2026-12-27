package com.yanlisdefteri.app.e2e

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.processing.work.ProcessingScheduler.Companion.PROCESSING_WORK
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.ForeignSources
import com.yanlisdefteri.app.testing.IdleWorkerFactory
import com.yanlisdefteri.app.testing.PermissionAnswers
import com.yanlisdefteri.app.testing.initQuietWorkManager
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.app.testing.seed.Seeded
import com.yanlisdefteri.app.testing.shareIntent
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.PhotoEntity
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.queue.NewPhoto
import com.yanlisdefteri.data.queue.PhotoProcessing
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val WORKING = "Fotoğraflar işleniyor"

/** Fotoğrafların gerçek uygulamaya girişi ve sıradaki hali; arka plan işi sıraya girer ama koşmaz. */
@RunWith(AndroidJUnit4::class)
@Seeded(Seed.EMPTY)
@Suppress("TooManyFunctions") // Her akış ve sıra durumu ayrı test ister.
class IntakeFlowE2eTest : AppE2eTest() {
    private val application: YanlisDefteriApplication = ApplicationProvider.getApplicationContext()
    private val sources by lazy { ForeignSources() }

    @Before
    fun prepare() {
        initQuietWorkManager(application, IdleWorkerFactory)
        PermissionAnswers.allowNotifications()
    }

    @After
    fun removeSharedFiles() = sources.close()

    private fun photos(): List<PhotoEntity> =
        runBlocking {
            val batch = checkNotNull(app.data.photoQueue.observeCurrent().first()) { "Sırada parti yok" }
            app.data.photoQueue
                .observePhotos(batch.batchId)
                .first()
        }

    private fun pendingWork(): List<WorkInfo> =
        WorkManager
            .getInstance(application)
            .getWorkInfosForUniqueWork(PROCESSING_WORK)
            .get()
            .filterNot { it.state.isFinished }

    private fun shareImagesAndImport(count: Int) {
        launch(shareIntent("image/jpeg", sources.images(count)))
        waitText("$count fotoğraf geldi")
        compose.onNodeWithText(Subject.SCIENCE.shortName).performScrollTo().performClick().assertIsSelected()

        click("$count fotoğrafı işle")

        shown(WORKING)
        val rows = photos()
        assertEquals(List(count) { PhotoSource.SHARE }, rows.map { it.source })
        assertEquals(List(count) { Subject.SCIENCE }, rows.map { it.subjectHint })
        assertEquals(count, rows.map { it.originalFile }.distinct().size)
    }

    // AKIS-11'in "işlenince defterde görünür" kısmı sonuç ekranlarını beklediği için kod yazılmadı.
    @Test
    fun oneSharedImageIsQueuedWithTheChosenSubject() = shareImagesAndImport(1)

    @Test
    fun threeSharedImagesAreQueuedWithTheChosenSubject() = shareImagesAndImport(3)

    /** İki fotoğraflık sıra; istenirse ilki deneme hakkı bitip işlenemez. */
    private fun seedQueue(failFirst: Boolean): List<String> =
        runBlocking {
            val queue = app.data.photoQueue
            val files = List(2) { number -> app.data.files.write(StoreFolder.ORIGINALS, "jpg") { it.write(number) } }
            val ids = queue.enqueue(files.map { NewPhoto(it, PhotoSource.CAMERA) })
            if (failFirst) {
                repeat(PhotoProcessing.MAX_ATTEMPTS) {
                    assertEquals(ids.first(), queue.claimNext()?.id)
                    queue.fail(ids.first())
                }
            }
            ids
        }

    private fun openQueue(total: Int) {
        launch()
        click("$total fotoğraf işleniyor")
        shown(WORKING)
    }

    @Test
    @Covers("ISL-05")
    fun retryPutsTheFailedPhotoBackIntoTheQueue() {
        val failed = seedQueue(failFirst = true).first()
        assertEquals(PhotoState.FAILED, photos().single { it.id == failed }.state)
        assertEquals(emptyList<WorkInfo>(), pendingWork())
        openQueue(total = 2)
        shown("İşlenemedi")

        click("Yeniden dene")

        waitGone("İşlenemedi")
        compose.onNode(hasText("Fotoğraf 1") and hasText("Sırada")).assertExists()
        assertEquals(PhotoState.QUEUED, photos().single { it.id == failed }.state)
        assertFalse(pendingWork().isEmpty())
    }

    @Test
    @Covers("ISL-01")
    fun leavingTheQueueKeepsThePhotosAndTheWork() {
        seedQueue(failFirst = false)
        runBlocking { app.container.processing.scheduler.startProcessing() }
        val work = pendingWork().map { it.id }
        assertFalse(work.isEmpty())
        openQueue(total = 2)

        tap("Geri")

        shown("2 fotoğraf işleniyor")
        assertEquals(work, pendingWork().map { it.id })
        assertEquals(List(2) { PhotoState.QUEUED }, photos().map { it.state })
    }
}
