package com.yanlisdefteri.app.e2e

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.WorkInfo
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.ForeignSources
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.app.testing.seed.Seeded
import com.yanlisdefteri.app.testing.shareIntent
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.db.PhotoState
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

/** Fotoğrafların gerçek uygulamaya girişi ve sıradaki hali; arka plan işi sıraya girer ama koşmaz. */
@RunWith(AndroidJUnit4::class)
@Seeded(Seed.EMPTY)
@Suppress("TooManyFunctions") // Her akış ve sıra durumu ayrı test ister.
class IntakeFlowE2eTest : QueueE2eBase() {
    private val sources by lazy { ForeignSources() }

    @After
    fun removeSharedFiles() = sources.close()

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

    @Test
    @Covers("ISL-05")
    fun retryPutsTheFailedPhotoBackIntoTheQueue() {
        val failed = seedPhotos(2).first()
        failNext(failed)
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
        seedPhotos(2)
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
