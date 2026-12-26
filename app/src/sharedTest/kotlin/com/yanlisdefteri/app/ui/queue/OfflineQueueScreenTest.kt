package com.yanlisdefteri.app.ui.queue

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.capture.PhotoQueue
import com.yanlisdefteri.app.capture.QueueStatus
import com.yanlisdefteri.app.testing.FakeConnectivity
import com.yanlisdefteri.app.testing.FakeQueue
import com.yanlisdefteri.app.testing.SilentQueue
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.testing.drawnPhoto
import com.yanlisdefteri.app.testing.queueItem
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class OfflineQueueScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val connectivity = FakeConnectivity(false)
    private val zone = ZoneId.of("Europe/Istanbul")
    private val clock = Clock.fixed(Instant.parse("2026-12-26T15:00:00Z"), zone)
    private val events = mutableListOf<String>()

    private fun show(queue: PhotoQueue) {
        val viewModel = OfflineQueueViewModel(queue, connectivity, clock)
        compose.setContent {
            YanlisDefteriTheme {
                OfflineQueueScreen(
                    viewModel = viewModel,
                    onBack = { events += "geri" },
                    onLabelManually = { events += "etiket $it" },
                    onOpenCamera = { events += "kamera" },
                )
            }
        }
    }

    private fun pending(
        id: String,
        time: String,
        questionId: String?,
    ) = queueItem(id, QueueStatus.LABEL_PENDING, addedAt = Instant.parse(time), questionId = questionId)

    @Test
    fun listsOnlyPendingQuestionsWithTheirTimes() {
        show(
            FakeQueue(
                listOf(
                    queueItem("1", QueueStatus.READY),
                    pending("2", "2026-12-26T13:10:00Z", "7"),
                    pending("3", "2026-12-25T13:11:00Z", "8"),
                ),
            ),
        )

        compose.onNodeWithText("İnternet yok, soruların kaydedildi").assertIsDisplayed()
        compose.onNodeWithText("Ders ve konular internet gelince kendiliğinden dolar.").assertIsDisplayed()
        compose.onNodeWithText("2 soru bekliyor").assertIsDisplayed()
        compose.onNode(hasText("Bugün 16.10") and hasText("Kaydedildi, etiket bekliyor")).assertIsDisplayed()
        compose.onNodeWithText("Dün 16.11").assertIsDisplayed()
        // Satırlar dokunulamaz: yalnız geri ve iki alt düğme.
        compose.onAllNodes(hasClickAction()).assertCountEquals(3)
    }

    @Test
    fun buttonsReportFirstPendingQuestion() {
        show(FakeQueue(listOf(pending("1", "2026-12-26T13:10:00Z", null), pending("2", "2026-12-26T13:12:00Z", "42"))))

        compose.onNodeWithText("Elle etiketle").performClick()
        compose.onNodeWithText("Soru çek").performClick()
        compose.onNodeWithContentDescription("Geri").performClick()

        assertEquals(listOf("etiket 42", "kamera", "geri"), events)
    }

    @Test
    fun threeQuestionsOfOnePhotoAreCountedAndLabelledOneByOne() {
        val questions = listOf("7", "8", "9").map { pending("1", "2026-12-26T13:10:00Z", it) }
        val queue = FakeQueue(questions)
        show(queue)

        compose.onNodeWithText("3 soru bekliyor").assertIsDisplayed()
        repeat(3) {
            compose.onNodeWithText("Elle etiketle").performClick()
            queue.items.value = queue.items.value.drop(1)
        }

        assertEquals(listOf("etiket 7", "etiket 8", "etiket 9"), events)
    }

    @Test
    fun manualLabelIsDisabledWithoutQuestion() {
        show(FakeQueue(listOf(pending("1", "2026-12-26T13:10:00Z", null))))

        compose.onNodeWithText("Elle etiketle").assertIsNotEnabled()
        compose.onNodeWithText("Soru çek").assertIsEnabled()
    }

    @Test
    fun comingOnlineChangesTitleAndEmptiesList() {
        val queue = FakeQueue(listOf(pending("1", "2026-12-26T13:10:00Z", "1")))
        show(queue)

        connectivity.online.value = true
        compose.onNodeWithText("İnternet geldi, etiketler doluyor").assertIsDisplayed()

        queue.items.value = listOf(queueItem("1", QueueStatus.READY))
        compose.onNodeWithText("Bekleyen soru yok").assertIsDisplayed()
        compose.onNodeWithText("Elle etiketle").assertIsNotEnabled()
    }

    @Test
    fun loadingShowsNeitherCountNorEmptyState() {
        show(SilentQueue())

        compose.onNodeWithText("Bekleyen soru yok").assertDoesNotExist()
        compose.onNodeWithText("soru bekliyor", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Elle etiketle").assertIsNotEnabled()
    }

    @Test
    fun capturesPendingList() {
        val items =
            (1..4).map {
                queueItem("$it", QueueStatus.LABEL_PENDING, drawnPhoto(it), questionId = "$it")
            }

        val files =
            compose.captureScreen("offline-pending") {
            OfflineQueueContent(
                OfflineQueueUiState(loading = false, pending = items, now = clock.instant(), zone = zone),
                {},
                {},
                {},
            )
        }

        assertTrue(files.all { it.length() > 0 })
    }

    @Test
    fun capturesOnlineEmpty() {
        val files =
            compose.captureScreen("offline-online-empty") {
            OfflineQueueContent(OfflineQueueUiState(loading = false, online = true), {}, {}, {})
        }

        assertTrue(files.all { it.length() > 0 })
    }
}
