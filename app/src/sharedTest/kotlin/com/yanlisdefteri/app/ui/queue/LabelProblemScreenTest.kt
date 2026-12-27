package com.yanlisdefteri.app.ui.queue

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.capture.QueueStatus
import com.yanlisdefteri.app.processing.LabelProblem
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.FakeConnectivity
import com.yanlisdefteri.app.testing.FakeNotificationPermission
import com.yanlisdefteri.app.testing.FakeQueue
import com.yanlisdefteri.app.testing.queueItem
import com.yanlisdefteri.app.testing.testOutbox
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock

private const val REJECTED = "Yapay zekâ ayarı kabul edilmedi, Ayarlar'dan adres, anahtar ve modeli kontrol et"
private const val UNREACHABLE = "Yapay zekâ sunucusuna ulaşılamadı, bağlantını ve adresi kontrol et"
private const val SERVER = "Yapay zekâ sunucusu yanıt vermiyor, yeniden denenecek"
private const val UNREADABLE = "Yapay zekâ yanıtı okunamadı, Ayarlar'dan modeli kontrol et"
private const val OFFLINE_STRIP = "İnternet yok, 1 soru etiket bekliyor"

@RunWith(AndroidJUnit4::class)
class LabelProblemScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val connectivity = FakeConnectivity()
    private val queue =
        FakeQueue(listOf(queueItem("1", QueueStatus.LABEL_PENDING, questionId = "1")))
    private var offlineOpened = 0

    private fun showQueue() {
        val viewModel = QueueViewModel(queue, connectivity, FakeNotificationPermission(), testOutbox())
        compose.setContent {
            YanlisDefteriTheme {
                QueueScreen(viewModel, onBack = {}, onAddPhotos = {}, onOpenResults = {}, onOpenOffline = { offlineOpened++ })
            }
        }
    }

    private fun showOffline() {
        val viewModel = OfflineQueueViewModel(queue, connectivity, Clock.systemUTC())
        compose.setContent {
            YanlisDefteriTheme { OfflineQueueScreen(viewModel, onBack = {}, onLabelManually = {}, onOpenCamera = {}) }
        }
    }

    private fun opensPendingListFrom(
        problem: LabelProblem,
        text: String,
    ) {
        queue.labelProblem.value = problem
        showQueue()

        compose.onNodeWithText(text).performClick()

        assertEquals(1, offlineOpened)
    }

    @Test
    @Covers("ISL-08")
    fun rejectedKeyIsNamedOnTheQueue() = opensPendingListFrom(LabelProblem.REJECTED, REJECTED)

    @Test
    @Covers("ISL-09")
    fun silentServerIsNamedOnTheQueue() = opensPendingListFrom(LabelProblem.SERVER, SERVER)

    @Test
    @Covers("ISL-14")
    fun unreadableAnswerIsNamedOnTheQueue() = opensPendingListFrom(LabelProblem.UNREADABLE, UNREADABLE)

    @Test
    @Covers("ISL-15")
    fun unreachableServerIsNamedOnTheQueueWhileOnline() = opensPendingListFrom(LabelProblem.OFFLINE, UNREACHABLE)

    @Test
    fun queueDropsTheReasonOnceNothingWaits() {
        queue.labelProblem.value = LabelProblem.OFFLINE
        showQueue()
        compose.onNodeWithText(UNREACHABLE).assertIsDisplayed()

        queue.items.value = listOf(queueItem("1", QueueStatus.READY, questionId = "1"))

        compose.onNodeWithText(UNREACHABLE).assertDoesNotExist()
    }

    @Test
    fun withoutConnectionTheQueueKeepsTheOfflineText() {
        queue.labelProblem.value = LabelProblem.REJECTED
        connectivity.online.value = false
        showQueue()

        compose.onNodeWithText(OFFLINE_STRIP).assertIsDisplayed()
        compose.onNodeWithText(REJECTED).assertDoesNotExist()
    }

    @Test
    fun pendingListNamesTheReasonOnlyWhileSomethingWaits() {
        queue.labelProblem.value = LabelProblem.SERVER
        showOffline()

        compose.onNodeWithText(SERVER).assertIsDisplayed()
        queue.labelProblem.value = LabelProblem.OFFLINE
        compose.onNodeWithText(UNREACHABLE).assertIsDisplayed()
        queue.labelProblem.value = null
        compose.onNodeWithText("İnternet geldi, etiketler doluyor").assertIsDisplayed()
        queue.labelProblem.value = LabelProblem.SERVER
        queue.items.value = emptyList()
        compose.onNodeWithText(SERVER).assertDoesNotExist()
    }
}
