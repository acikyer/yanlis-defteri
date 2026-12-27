package com.yanlisdefteri.app.ui.queue

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.capture.CaptureOutbox
import com.yanlisdefteri.app.capture.QueueStatus
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.FakeConnectivity
import com.yanlisdefteri.app.testing.FakeIntake
import com.yanlisdefteri.app.testing.FakeNotificationPermission
import com.yanlisdefteri.app.testing.FakeQueue
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.testing.queueItem
import com.yanlisdefteri.app.testing.testOutbox
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException

private const val TITLE = "2 fotoğraf eklenemedi"

/** Sıraya yazılamayan çekimlerin şeridi. */
@RunWith(AndroidJUnit4::class)
class QueueUnsavedTest {
    @get:Rule
    val compose = createComposeRule()

    private val intake = FakeIntake()
    private val queue = FakeQueue()

    private fun failing(): CaptureOutbox {
        intake.failure = IOException("disk")
        val outbox = testOutbox(intake)
        compose.runOnUiThread {
            listOf(null, "5").forEach { replaces ->
                val shot = requireNotNull(outbox.open(replaces))
                shot.file.writeText("a")
                outbox.commit(shot)
            }
        }
        return outbox
    }

    private fun show(outbox: CaptureOutbox) {
        val model = QueueViewModel(queue, FakeConnectivity(), FakeNotificationPermission(), outbox)
        compose.setContent {
            YanlisDefteriTheme { QueueScreen(model, {}, {}, {}, {}) }
        }
        compose.waitForIdle()
    }

    @Test
    @Covers("ISL-10")
    fun emptyQueueShowsTheStripAndRetryAddsThem() {
        val outbox = failing()
        show(outbox)
        compose.onNodeWithText(TITLE).assertIsDisplayed()
        compose.onNodeWithText("Sırada fotoğraf yok").assertIsDisplayed()

        intake.failure = null
        intake.calls.clear()
        compose.onNodeWithText("Yeniden dene").performClick()
        compose.waitForIdle()

        assertEquals(listOf(null, "5"), intake.calls.map { it.replacesPhotoId })
        compose.onNodeWithText(TITLE).assertDoesNotExist()
    }

    /** Sırada hazır bir fotoğraf, yanında eklenemeyen iki çekim; onay penceresi açık. */
    private fun askToDelete(): List<File> {
        queue.items.value = listOf(queueItem("1", QueueStatus.READY))
        val outbox = failing()
        show(outbox)
        val files = intake.calls.map { it.file }.distinct()
        compose.onNodeWithText("Sil").performClick()
        compose.waitForIdle()
        return files
    }

    @Test
    @Covers("ISL-11")
    fun deletingAsksFirstAndKeepsThePhotos() {
        val files = askToDelete()

        compose.onNodeWithText("Eklenemeyen 2 fotoğraf telefondan silinecek.").assertIsDisplayed()
        compose.onNodeWithText("Vazgeç").assertIsDisplayed()
        assertEquals(2, files.size)
        assertTrue(files.all { it.exists() })
    }

    @Test
    @Covers("ISL-12")
    fun confirmingDeletesTheUnsavedPhotosOnly() {
        val files = askToDelete()

        compose.onAllNodesWithText("Sil")[1].performClick()
        compose.waitForIdle()

        assertFalse(files.any { it.exists() })
        compose.onNodeWithText(TITLE).assertDoesNotExist()
        compose.onNodeWithText("Vazgeç").assertDoesNotExist()
        compose.onNodeWithText("Fotoğraf 1").assertIsDisplayed()
    }

    @Test
    @Covers("ISL-13")
    fun cancellingClosesTheQuestionAndKeepsThePhotos() {
        val files = askToDelete()
        val adds = intake.calls.size

        compose.onNodeWithText("Vazgeç").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Vazgeç").assertDoesNotExist()
        compose.onNodeWithText(TITLE).assertIsDisplayed()
        assertTrue(files.all { it.exists() })
        assertEquals(adds, intake.calls.size)
    }

    @Test
    fun theQuestionClosesWithTheStripAndDoesNotReturn() {
        queue.items.value = listOf(queueItem("1", QueueStatus.READY))
        val outbox = failing()
        show(outbox)
        compose.onNodeWithText("Sil").performClick()

        intake.failure = null
        compose.runOnUiThread { outbox.retry() }
        compose.waitForIdle()
        compose.onNodeWithText("Vazgeç").assertDoesNotExist()

        intake.failure = IOException("disk")
        compose.runOnUiThread {
            val shot = requireNotNull(outbox.open(null))
            shot.file.writeText("new")
            outbox.commit(shot)
        }
        compose.waitForIdle()

        compose.onNodeWithText("1 fotoğraf eklenemedi").assertIsDisplayed()
        compose.onNodeWithText("Vazgeç").assertDoesNotExist()
    }

    @Test
    fun stripScreenshot() {
        val items = listOf(queueItem("1", QueueStatus.READY), queueItem("2", QueueStatus.PROCESSING))

        compose.captureScreen("queue-unsaved") {
            QueueContent(QueueUiState(loading = false, items = items, unsavedCount = 2), {}, {}, {}, {}, {})
        }
        compose.onNodeWithText(TITLE).assertIsDisplayed()
    }
}
