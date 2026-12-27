package com.yanlisdefteri.app.flow

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.shareIntent
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.db.QuestionStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Başka uygulamadan paylaşılan görseller: gerçek ekranlar, işlem hattı ve OpenCV ile deftere kadar. */
@RunWith(AndroidJUnit4::class)
class SharedImagesFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val robot by lazy { FlowRobot(compose) }

    @Before
    fun setUp() {
        robot.setUp()
    }

    @After
    fun tearDown() {
        robot.tearDown()
    }

    @Test
    @Covers("AKIS-11")
    fun oneSharedImageIsProcessedAndShownInTheNotebook() = shareUpToTheNotebook(1)

    @Test
    @Covers("AKIS-11")
    fun threeSharedImagesAreProcessedAndShownInTheNotebook() = shareUpToTheNotebook(3)

    private fun shareUpToTheNotebook(count: Int) =
        with(robot) {
            val uris = List(count) { FlowDevice.share(application, oneQuestionPage(application.cacheDir, it)) }
            val intent = shareIntent("image/jpeg", uris).setClass(application, MainActivity::class.java)
            ActivityScenario.launch<MainActivity>(intent).use {
                see("$count fotoğraf geldi")
                tap("$count fotoğrafı işle")
                tap("Sonuçları gör")
                see("$count soru hazır")

                tap("$count soruyu deftere kaydet")

                see("Defter")
                see("$count soru")
                val rows = hasText("Konusuz soru") and hasClickAction()
                waitUntil { compose.onAllNodes(rows).fetchSemanticsNodes().size == count }
                val saved = created()
                assertEquals(List(count) { QuestionStatus.SAVED }, saved.map { it.status })
                assertEquals(count, saved.map { it.photoId }.distinct().size)
                val batch = runBlocking { checkNotNull(data.photoQueue.observeCurrent().first()) }
                val photos = runBlocking { data.photoQueue.observePhotos(batch.batchId).first() }
                assertEquals(List(count) { PhotoSource.SHARE }, photos.map { it.source })
                assertEquals(photos.map { it.id }.toSet(), saved.map { it.photoId }.toSet())
            }
        }
}
