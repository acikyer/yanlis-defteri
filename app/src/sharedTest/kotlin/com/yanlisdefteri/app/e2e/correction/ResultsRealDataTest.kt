@file:Suppress("InvalidPackageDeclaration", "ktlint:standard:package-name")

package com.yanlisdefteri.app.flow.correction

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.flow.see
import com.yanlisdefteri.app.flow.tap
import com.yanlisdefteri.app.flow.tapDescription
import com.yanlisdefteri.app.flow.waitUntil
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.samples.SamplePage
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.data.db.PhotoState
import com.yanlisdefteri.data.files.StoreFolder
import com.yanlisdefteri.data.queue.NewPhoto
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ResultsRealDataTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val flow by lazy { CorrectionFlow(compose) }
    private val robot get() = flow.robot

    @Before
    fun setUp() = flow.setUp()

    @After
    fun tearDown() = flow.tearDown()

    @Test
    @Covers("SON-06", "SON-01")
    fun draftsSurviveLeavingAndADoubleTapSavesThemOnce() {
        flow.seed(flow.sample(SamplePage.CLEAN))
        flow.openResults()
        robot.see("1 soru hazır")

        robot.tapDescription("Geri")
        robot.see("1 soru hazır")
        assertEquals(1, flow.drafts().size)

        robot.tap("1 soru hazır")
        robot.see("Dokunup kontrol edebilirsin")
        val save = compose.onNodeWithText("1 soruyu deftere kaydet").fetchSemanticsNode()
        val click = checkNotNull(save.config[SemanticsActions.OnClick].action)
        compose.runOnUiThread {
            click()
            click()
        }

        robot.see("Defter")
        robot.see("1 soru")
        assertEquals(1, flow.saved().size)
        assertTrue(flow.drafts().isEmpty())
    }

    @Test
    @Covers("SON-11", "SON-12", "SON-09")
    fun aPhotoIsDeletedOnlyAfterConfirmation() {
        val photoId = flow.seed(flow.unreadablyBlurred()).single()
        val file = flow.originalFile(photoId)
        flow.openResults()
        robot.see("Fotoğraf bulanık")

        robot.tap("Fotoğrafı sil")
        robot.see("Fotoğraf silinsin mi?")
        robot.tap("Vazgeç")
        compose.onNodeWithText("Fotoğraf silinsin mi?").assertDoesNotExist()
        assertEquals(1, flow.retakes().size)
        assertTrue(file.exists())

        robot.tap("Fotoğrafı sil")
        robot.tap("Sil")

        robot.see("Sonuç yok")
        robot.waitUntil { flow.problems().isEmpty() }
        assertFalse(file.exists())
    }

    @Test
    @Covers("SON-10")
    fun aFailedPhotoIsQueuedAgainAndBecomesAQuestion() {
        val data = flow.data
        val original = runBlocking { data.files.write(StoreFolder.ORIGINALS, "jpg") { it.write(1) } }
        runBlocking {
            data.photoQueue.enqueue(listOf(NewPhoto(original, PhotoSource.CAMERA)))
            robot.application.container.processing.scheduler
                .startProcessing()
        }
        robot.waitUntil { flow.problems().singleOrNull()?.state == PhotoState.FAILED }
        flow.openResults()
        robot.see("İşlenemedi")
        flow.sample(SamplePage.CLEAN).copyTo(data.files.file(original), overwrite = true)

        robot.tap("Yeniden dene")

        robot.see("1 soru hazır")
        robot.waitUntil { flow.problems().isEmpty() }
        assertEquals(1, flow.drafts().size)
    }
}
