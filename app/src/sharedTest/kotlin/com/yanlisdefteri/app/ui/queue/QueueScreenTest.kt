package com.yanlisdefteri.app.ui.queue

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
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
import com.yanlisdefteri.app.testing.SilentQueue
import com.yanlisdefteri.app.testing.queueItem
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions")
class QueueScreenTest {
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

    @Test
    fun countsFinishedPhotosWhileWorking() {
        show(
            queue(
                QueueStatus.READY,
                QueueStatus.LABEL_PENDING,
                QueueStatus.RETAKE,
                QueueStatus.FAILED,
                QueueStatus.PROCESSING,
                QueueStatus.QUEUED,
            ),
        )

        compose.onNodeWithText("Fotoğraflar işleniyor").assertIsDisplayed()
        compose.onNodeWithText("/ 6 bitti").assertIsDisplayed()
        compose.onNodeWithText("4").assertIsDisplayed()
        compose.onNodeWithText("Beklemene gerek yok, uygulamadan çıkabilirsin. Bitince bildirim gelir.").assertIsDisplayed()
        compose.onNodeWithText("Sonuçları gör").assertDoesNotExist()
        compose.onNodeWithText("Sıraya fotoğraf ekle").performClick()
        compose.onNodeWithContentDescription("Geri").performClick()
        assertEquals(listOf("ekle", "geri"), events)
    }

    @Test
    fun disabledNotificationsChangeTheMessage() {
        permission.enabled = false
        show(queue(QueueStatus.QUEUED))

        compose
            .onNodeWithText("Beklemene gerek yok, uygulamadan çıkabilirsin. Bildirim kapalı, bitince buradan bakabilirsin.")
            .assertIsDisplayed()
    }

    @Test
    fun finishedQueueOffersResultsFirst() {
        show(queue(QueueStatus.READY, QueueStatus.READY, QueueStatus.RETAKE))

        compose.onNodeWithText("Fotoğraflar hazır").assertIsDisplayed()
        compose.onNodeWithText("2 fotoğraf hazır, 1 tanesi yeniden çekilmeli.").assertIsDisplayed()
        compose.onNodeWithText("Sonuçları gör").performClick()
        compose.onNodeWithText("Sıraya fotoğraf ekle").performClick()
        assertEquals(listOf("sonuç", "ekle"), events)
    }

    @Test
    fun finishedMessageCoversEveryOutcome() {
        val queue = queue(QueueStatus.READY)
        show(queue)
        compose.onNodeWithText("1 fotoğraf hazır.").assertIsDisplayed()

        queue.items.value = listOf(queueItem("1", QueueStatus.RETAKE), queueItem("2", QueueStatus.FAILED))
        compose.onNodeWithText("1 fotoğraf yeniden çekilmeli, 1 tanesi işlenemedi.").assertIsDisplayed()

        queue.items.value = listOf(queueItem("2", QueueStatus.FAILED))
        compose.onNodeWithText("1 fotoğraf işlenemedi.").assertIsDisplayed()
    }

    @Test
    fun emptyQueueOffersAdding() {
        show(FakeQueue())

        compose.onNodeWithText("Sırada fotoğraf yok").assertIsDisplayed()
        compose.onNodeWithText("Sıraya fotoğraf ekle").performClick()
        compose.onNodeWithContentDescription("Geri").performClick()
        assertEquals(listOf("ekle", "geri"), events)
    }

    @Test
    fun loadingShowsOnlyBack() {
        show(SilentQueue())

        compose.onNodeWithText("Fotoğraf sırası").assertIsDisplayed()
        compose.onNodeWithText("Sırada fotoğraf yok").assertDoesNotExist()
        compose.onAllNodes(hasClickAction()).assertCountEquals(1)
    }

    @Test
    fun offlineStripCountsPendingLabelsOfEarlierBatches() {
        connectivity.online.value = false
        val queue = queue(QueueStatus.READY)
        queue.waiting = List(3) { queueItem("eski-$it", QueueStatus.LABEL_PENDING) }

        show(queue)

        compose.onNodeWithText("İnternet yok, 3 soru etiket bekliyor").assertIsDisplayed()
    }

    @Test
    fun offlineStripCountsEveryQuestionOfOnePhoto() {
        connectivity.online.value = false
        val queue = queue(QueueStatus.LABEL_PENDING)
        queue.waiting = listOf("7", "8", "9").map { queueItem("1", QueueStatus.LABEL_PENDING, questionId = it) }

        show(queue)

        compose.onNodeWithText("İnternet yok, 3 soru etiket bekliyor").assertIsDisplayed()
    }

    @Test
    fun earlierProblemsStayListedWithoutChangingTheProgress() {
        val queue = queue(QueueStatus.READY)
        queue.items.value += queueItem("eski", QueueStatus.FAILED).copy(earlier = true)

        show(queue)

        compose.onNodeWithText("Fotoğraflar hazır").assertIsDisplayed()
        compose.onNodeWithText("/ 1 bitti").assertIsDisplayed()
        compose.onNodeWithText("1 fotoğraf hazır.").assertIsDisplayed()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Yeniden dene"))
        compose.onNodeWithText("Yeniden dene").assertIsDisplayed()
    }

    @Test
    fun offlineStripAppearsOnlyWithPendingLabels() {
        connectivity.online.value = false
        val queue = queue(QueueStatus.LABEL_PENDING, QueueStatus.LABEL_PENDING)
        show(queue)

        compose.onNodeWithText("İnternet yok, 2 soru etiket bekliyor").performClick()
        assertEquals(listOf("çevrimdışı"), events)

        connectivity.online.value = true
        compose.onNodeWithText("İnternet yok, 2 soru etiket bekliyor").assertDoesNotExist()
        connectivity.online.value = false
        queue.items.value = listOf(queueItem("1", QueueStatus.READY))
        compose.onNodeWithText("İnternet yok", substring = true).assertDoesNotExist()
    }
}
