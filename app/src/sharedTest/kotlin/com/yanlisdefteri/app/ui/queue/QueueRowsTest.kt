package com.yanlisdefteri.app.ui.queue

import com.yanlisdefteri.app.capture.QueueStep
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.capture.PhotoQueue
import com.yanlisdefteri.app.capture.QueueStatus
import com.yanlisdefteri.app.testing.testOutbox
import com.yanlisdefteri.app.testing.FakeConnectivity
import com.yanlisdefteri.app.testing.FakeNotificationPermission
import com.yanlisdefteri.app.testing.FakeQueue
import com.yanlisdefteri.app.testing.queueItem
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import kotlinx.coroutines.CompletableDeferred
import com.yanlisdefteri.app.testing.Covers
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class QueueRowsTest {
    @get:Rule
    val compose = createComposeRule()

    private val connectivity = FakeConnectivity()
    private val permission = FakeNotificationPermission()
    private val events = mutableListOf<String>()

    private fun show(queue: PhotoQueue) {
        val viewModel = QueueViewModel(queue, connectivity, permission, testOutbox())
        compose.setContent {
            YanlisDefteriTheme {
                QueueScreen(
                    viewModel = viewModel,
                    onBack = { events += "geri" },
                    onAddPhotos = { events += "ekle" },
                    onOpenResults = { events += "sonuç" },
                    onOpenOffline = { events += "çevrimdışı" },
                )
            }
        }
    }

    private fun queue(vararg statuses: QueueStatus) =
        FakeQueue(statuses.mapIndexed { index, status -> queueItem("${index + 1}", status) })

    private fun row(text: String) {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
    }

    @Test
    fun onlyReadyAndRetakeRowsOpenResults() {
        show(queue(QueueStatus.READY, QueueStatus.RETAKE, QueueStatus.LABEL_PENDING, QueueStatus.PROCESSING, QueueStatus.QUEUED))

        row("Fotoğraf 1")
        compose.onNodeWithText("Fotoğraf 1").performClick()
        row("Fotoğraf 2")
        compose.onNodeWithText("Fotoğraf 2").performClick()
        assertEquals(listOf("sonuç", "sonuç"), events)
        listOf(3 to "Kaydedildi, etiket bekliyor", 4 to "İşleniyor", 5 to "Sırada").forEach { (number, status) ->
            row("Fotoğraf $number")
            compose.onNode(hasText("Fotoğraf $number") and hasText(status)).assertIsDisplayed()
            compose.onAllNodes(hasText("Fotoğraf $number") and hasClickAction()).assertCountEquals(0)
        }
    }

    @Test
    @Covers("ISL-05")
    fun failedRowRetriesOnceWhileRunning() {
        val queue = queue(QueueStatus.FAILED)
        queue.retryGate = CompletableDeferred()
        show(queue)

        compose.onNodeWithText("İşlenemedi").assertIsDisplayed()
        compose.onNodeWithText("Yeniden dene").performClick()
        compose.onNodeWithText("Yeniden dene").assertIsNotEnabled()
        compose.runOnIdle { queue.retryGate?.complete(Unit) }
        compose.onNodeWithText("Yeniden dene").assertIsEnabled()

        assertEquals(listOf("1"), queue.retried)
    }

    @Test
    fun failedRetryIsReported() {
        val queue = queue(QueueStatus.FAILED)
        queue.retryError = IOException("yazılamadı")
        show(queue)

        compose.onNodeWithText("Yeniden dene").performClick()

        compose.onNodeWithText("Yeniden denenemedi. Biraz sonra bir daha dokun.").assertIsDisplayed()
    }

    @Test
    fun processingRowNamesItsStep() {
        val queue = queue(QueueStatus.PROCESSING)
        show(queue)
        val texts =
            mapOf(
                QueueStep.MEASURING to "Fotoğraf ölçülüyor",
                QueueStep.ANALYZING to "Soru aranıyor",
                QueueStep.CROPPING to "Kırpılıyor",
                QueueStep.STRAIGHTENING to "Düzleştiriliyor, gölge alınıyor",
                QueueStep.CHECKING to "Sonuç kontrol ediliyor",
                QueueStep.SAVING to "Kaydediliyor",
                null to "İşleniyor",
            )
        assertEquals(QueueStep.entries.toSet(), texts.keys.filterNotNull().toSet())

        texts.forEach { (step, text) ->
            queue.items.value = listOf(queueItem("1", QueueStatus.PROCESSING, step = step))

            compose.onNodeWithText(text).assertIsDisplayed()
        }
    }

    @Test
    fun stepIsIgnoredOutsideProcessing() {
        show(FakeQueue(listOf(queueItem("1", QueueStatus.QUEUED, step = QueueStep.SAVING))))

        compose.onNodeWithText("Sırada").assertIsDisplayed()
    }
}
