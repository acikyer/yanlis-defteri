package com.yanlisdefteri.app.e2e

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.yanlisdefteri.app.YanlisDefteriApplication
import com.yanlisdefteri.app.testing.IdleWorkerFactory
import com.yanlisdefteri.app.testing.PermissionAnswers
import com.yanlisdefteri.app.testing.initQuietWorkManager
import com.yanlisdefteri.app.testing.samples.SampleFiles
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.app.testing.seed.Seeded
import com.yanlisdefteri.app.testing.shareIntent
import com.yanlisdefteri.data.db.PhotoSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** PdfRenderer Robolectric'te çalışmadığı için yalnız telefonda koşar. */
@RunWith(AndroidJUnit4::class)
@Seeded(Seed.EMPTY)
@SdkSuppress(minSdkVersion = 29)
class PdfShareFlowTest : AppE2eTest() {
    private val application: YanlisDefteriApplication = ApplicationProvider.getApplicationContext()
    private val files = SampleFiles(application)

    @Before
    fun prepare() {
        initQuietWorkManager(application, IdleWorkerFactory)
        PermissionAnswers.allowNotifications()
    }

    @After
    fun removeSharedFiles() = files.close()

    // AKIS-12'deki soruların ayrı gelmesi burada doğrulanamadığı için kod yazılmadı.
    @Test
    fun twoPdfPagesAreQueuedAsSeparatePhotos() {
        launch(shareIntent("application/pdf", listOf(files.pdf())))
        tap("Sayfa 1")
        tap("Sayfa 2")

        click("2 sayfadaki soruları ayır")

        shown("Fotoğraflar işleniyor")
        val rows =
            runBlocking {
                val batch =
                    checkNotNull(
                        app.data.photoQueue
                            .observeCurrent()
                            .first(),
                    ) { "Sırada parti yok" }
                app.data.photoQueue
                    .observePhotos(batch.batchId)
                    .first()
            }
        assertEquals(List(2) { PhotoSource.PDF }, rows.map { it.source })
        val contents =
            rows.map {
                app.data.files
                    .file(it.originalFile)
                    .readBytes()
                    .toList()
            }
        assertEquals(2, contents.distinct().size)
    }
}
