package com.yanlisdefteri.app.ui.results

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.ui.components.LocalImageContext
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DuplicateScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    private val actions =
        DuplicateActions(
            onBack = { events += "back" },
            onDiscardNew = { events += "discard $it" },
            onKeepBoth = { events += "keepBoth $it" },
            onRetry = { events += "retry" },
        )

    private val state = DuplicateUiState(questionId = "2", pair = pair(), today = TODAY)

    private fun show(state: DuplicateUiState) {
        compose.setContent { YanlisDefteriTheme { DuplicateScreen(state, actions) } }
    }

    @Test
    fun ayn01ToAyn03ButtonsReportTheirDecision() {
        show(state)

        compose.onNodeWithText("Bugün").assertExists()
        compose.onNodeWithText("12 Aralık, Üçgenler").assertExists()
        compose.onNodeWithText("Defterdeki soru 2 kez tekrar edildi, ikisinde de çözülemedi.").assertExists()
        compose.onNodeWithContentDescription("Geri").performClick()
        compose.onNodeWithText("Yenisini ekleme").assertIsDisplayed().performClick()
        compose.onNodeWithText("Farklı soru, ikisi de kalsın").assertIsDisplayed().performClick()

        assertEquals(listOf("back", "discard 2", "keepBoth 2"), events)
    }

    @Test
    fun decisionButtonsAreDisabledWhileDecidingAndErrorIsShown() {
        var current by mutableStateOf(state.copy(deciding = true))
        compose.setContent { YanlisDefteriTheme { DuplicateScreen(current, actions) } }

        compose.onNodeWithText("Yenisini ekleme").assertIsNotEnabled()
        compose.onNodeWithText("Farklı soru, ikisi de kalsın").assertIsNotEnabled()

        current = state.copy(actionError = ResultsError.UNKNOWN)
        compose.onNodeWithText("Beklenmeyen bir hata oldu. Yeniden dene.").assertIsDisplayed()
    }

    @Test
    fun decisionButtonsAreDisabledRightAfterANewPairAppears() {
        show(state.copy(locked = true))

        compose.onNodeWithText("Yenisini ekleme").assertIsNotEnabled()
        compose.onNodeWithText("Farklı soru, ikisi de kalsın").assertIsNotEnabled()
    }

    @Test
    fun anUnsavedTwinHasNoNotebookWordingOrReviewLine() {
        show(state.copy(pair = pair().copy(existingIsDraft = true)))

        compose.onNodeWithText("Bu soru iki kez eklendi").assertIsDisplayed()
        compose.onNodeWithText("Önceki fotoğraf").assertIsDisplayed()
        compose.onNodeWithText("Defterdeki").assertDoesNotExist()
        compose.onNodeWithText("Defterdeki soru", substring = true).assertDoesNotExist()
    }

    @Test
    fun loadErrorOffersRetry() {
        show(DuplicateUiState(loadError = ResultsError.STORAGE))

        compose.onNodeWithText("Yeniden dene").performClick()

        assertEquals(listOf("retry"), events)
    }

    @Test
    fun duplicateScreenshot() {
        val lines = listOf("Bir merdiven duvara", "yaslanmıştır.", "", "Yükseklik kaç m?", "A) 10   B) 11")
        val shown = state.copy(pair = pair(newPath = sampleImage("yeni", lines), existingPath = sampleImage("eski", lines)))

        compose.captureScreen("duplicate") {
            CompositionLocalProvider(LocalImageContext provides Dispatchers.Unconfined) { DuplicateScreen(shown, actions) }
        }
    }

    @Test
    fun narrowScreenWithLargeFontKeepsDecisionsVisible() {
        compose.captureScreen("duplicate-large-font") { NarrowLargeFont { DuplicateScreen(state, actions) } }

        compose.onNodeWithText("Yenisini ekleme").assertIsDisplayed()
        compose.onNodeWithText("Farklı soru, ikisi de kalsın").assertIsDisplayed()
    }
}
