package com.yanlisdefteri.app.ui.home

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.testing.emptySummary
import com.yanlisdefteri.app.testing.fullSummary
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    private val actions =
        HomeActions(
            onTakePhoto = { events += "photo" },
            onOpenGallery = { events += "gallery" },
            onScanQr = { events += "qr" },
            onOpenSettings = { events += "settings" },
            onOpenQueue = { events += "queue" },
            onOpenResults = { events += "results" },
            onMakeA4 = { events += "a4" },
            onReview = { events += "review" },
            onOpenTopic = { events += "topic:$it" },
            onStartExam = { events += "exam" },
            onRetry = { events += "retry" },
        )

    private fun show(state: HomeUiState) = compose.setContent { YanlisDefteriTheme { HomeScreen(state, actions) } }

    @Test
    fun everyButtonReportsItsOwnEvent() {
        show(HomeUiState.Ready(fullSummary))

        compose.onNodeWithContentDescription("Karekod oku").performClick()
        compose.onNodeWithContentDescription("Ayarlar").performClick()
        listOf("Fotoğraf çek", "Galeri").forEach { compose.onNodeWithText(it).assertHeightIsAtLeast(48.dp).performClick() }
        listOf(
            "10 fotoğraf işleniyor",
            "8 soru hazır",
            "A4 hazırla",
            "Bugün tekrar edilecek",
            "Olasılık konusunda bu ay 5. yanlış",
            "Süreli deneme",
        ).forEach { compose.onNodeWithText(it).performScrollTo().assertHeightIsAtLeast(48.dp).performClick() }

        assertEquals(
            listOf("qr", "settings", "photo", "gallery", "queue", "results", "a4", "review", "topic:probability", "exam"),
            events,
        )
    }

    @Test
    fun fullHomeShowsCountsAndHeading() {
        val files = compose.captureScreen("home-full") { HomeScreen(HomeUiState.Ready(fullSummary), actions) }

        compose.onNode(isHeading()).assertIsDisplayed()
        listOf("6/10", "Kontrol edip deftere kaydet", "Defterde 48 soru var", "Hedefin 10 soru, 4 tanesi bitti")
            .forEach { compose.onNodeWithText(it).assertExists() }
        assertTrue(files.all { it.length() > 0 })
    }

    @Test
    fun finishedReviewIsInformationOnly() {
        val summary = fullSummary.copy(dueToday = 0, doneToday = 10, processing = null, draftCount = 0)
        compose.captureScreen("home-review-done") { HomeScreen(HomeUiState.Ready(summary), actions) }

        compose.onNodeWithText("Bugünkü tekrarlar bitti").assertIsDisplayed().assertHasNoClickAction()
        compose.onNodeWithText("Bugün tekrar edilecek").assertDoesNotExist()
        compose.onNodeWithText("10 fotoğraf işleniyor").assertDoesNotExist()
        compose.onNodeWithText("8 soru hazır").assertDoesNotExist()
    }

    @Test
    fun nothingDueAndNothingDoneSaysSo() {
        show(HomeUiState.Ready(fullSummary.copy(dueToday = 0, doneToday = 0, repeatedMistake = null)))

        compose.onNodeWithText("Bugün tekrar yok").assertHasNoClickAction()
        compose.onNodeWithText("Olasılık konusunda bu ay 5. yanlış").assertDoesNotExist()
    }

    @Test
    fun untouchedGoalAndFinishedQueueReadNaturally() {
        val summary = fullSummary.copy(doneToday = 0, processing = ProcessingProgress(10, 10))
        show(HomeUiState.Ready(summary))

        compose.onNodeWithText("Hedefin 10 soru, henüz başlamadın").assertExists()
        compose.onNodeWithText("10 fotoğraf işleniyor").assertDoesNotExist()
    }

    @Test
    fun firstLaunchWelcomesWithoutQrOrNotebookRows() {
        compose.captureScreen("home-empty") { HomeScreen(HomeUiState.Ready(emptySummary), actions) }

        listOf(
            "İlk yanlışını ekle",
            "Fotoğrafını çek",
            "Uygulama düzeltip etiketlesin",
            "A4’e bas ya da öğretmenine gönder",
        ).forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNodeWithContentDescription("Karekod oku").assertDoesNotExist()
        listOf("A4 hazırla", "Süreli deneme", "Bugün tekrar yok").forEach { compose.onNodeWithText(it).assertDoesNotExist() }
        // Fotoğraf çek, Galeri ve Ayarlar dışında dokunulacak bir şey yok.
        compose.onAllNodes(hasClickAction()).assertCountEquals(3)
    }

    @Test
    fun firstPhotosStillShowQueueAndResults() {
        val summary = emptySummary.copy(draftCount = 2, processing = ProcessingProgress(1, 3))
        compose.captureScreen("home-first-photos") { HomeScreen(HomeUiState.Ready(summary), actions) }

        compose.onNodeWithText("3 fotoğraf işleniyor").assertHasClickAction()
        compose.onNodeWithText("2 soru hazır").assertHasClickAction()
        compose.onNodeWithText("İlk yanlışını ekle").assertExists()
    }

    @Test
    fun loadingShowsNeitherWelcomeNorRows() {
        show(HomeUiState.Loading)

        compose.onNodeWithContentDescription("Yükleniyor").assertIsDisplayed()
        compose.onNodeWithText("İlk yanlışını ekle").assertDoesNotExist()
        compose.onNodeWithText("A4 hazırla").assertDoesNotExist()
    }

    @Test
    fun errorOffersRetry() {
        compose.captureScreen("home-error") { HomeScreen(HomeUiState.Error, actions) }

        compose.onNodeWithText("Defter açılamadı").assertIsDisplayed()
        compose.onNodeWithText("Yeniden dene").performClick()

        assertEquals(listOf("retry"), events)
    }
}
