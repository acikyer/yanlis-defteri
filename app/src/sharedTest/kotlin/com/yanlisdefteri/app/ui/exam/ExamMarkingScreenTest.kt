package com.yanlisdefteri.app.ui.exam

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.exam.ExamError
import com.yanlisdefteri.app.exam.ExamUiState
import com.yanlisdefteri.app.testing.InlineImages
import com.yanlisdefteri.app.testing.SmallScreenLargeFont
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.testing.examQuestions
import com.yanlisdefteri.app.testing.questionImage
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExamMarkingScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val questions = examQuestions(10, questionImage(2))
    private val marks = mapOf(1L to true, 2L to true, 3L to false, 4L to true, 5L to true, 6L to false, 7L to true)
    private val marked = mutableListOf<Pair<Long, Boolean>>()
    private var saves = 0
    private val state = ExamUiState.Marking(questions, marks, timeUp = true)

    private fun show(current: () -> ExamUiState.Marking) =
        compose.setContent {
            YanlisDefteriTheme {
                InlineImages { ExamMarkingScreen(current(), { id, solved -> marked.add(id to solved) }, { saves++ }) }
            }
        }

    @Test
    fun largeFontOnSmallScreenKeepsButtonsVisibleAndListScrolls() {
        compose.setContent { SmallScreenLargeFont { InlineImages { ExamMarkingScreen(state, { _, _ -> }, {}) } } }

        compose.onNodeWithText("Sonucu kaydet").assertIsDisplayed()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(10)
        compose.onNodeWithContentDescription("10. soru çözdüm").assertIsDisplayed().assertWidthIsAtLeast(48.dp)
    }

    @Test
    fun showsProgressAndSelectableMarkButtons() {
        compose.captureScreen("exam-marking", ready = { imagesLoaded() }) {
            InlineImages { ExamMarkingScreen(state, { id, solved -> marked.add(id to solved) }, { saves++ }) }
        }

        compose.onNodeWithText("Süre bitti").assertIsDisplayed()
        compose.onNodeWithText("Kâğıdına bak, her soruyu işaretle. 7 / 10 işaretlendi.").assertIsDisplayed()
        compose.onNodeWithContentDescription("1. soru çözdüm").assertIsSelected()
        compose.onNodeWithContentDescription("1. soru çözemedim")
            .assertIsNotSelected()
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
            .performClick()
        compose.onNodeWithContentDescription("3. soru çözdüm").performClick()
        compose.onNodeWithText("Sonucu kaydet").performClick()

        assertEquals(listOf(1L to false, 3L to true), marked)
        assertEquals(1, saves)
    }

    private fun imagesLoaded(): Boolean =
        compose.onAllNodes(hasText("Fotoğraf açılamadı.")).fetchSemanticsNodes().isEmpty()

    @Test
    fun blockedSaveSaysHowManyAndScrollsToFirstUnmarked() {
        val many = examQuestions(30)
        var current by mutableStateOf(ExamUiState.Marking(many, (1L..20L).associateWith { true }, timeUp = false))
        show { current }
        compose.onNodeWithText("Deneme bitti").assertIsDisplayed()

        current = current.copy(blockedAttempts = 1)

        compose.onNodeWithText("10 soru işaretlenmedi.").assertIsDisplayed()
        compose.onNodeWithContentDescription("21. soru çözdüm").assertIsDisplayed()
    }

    @Test
    fun savingDisablesButtonsAndSaveErrorIsShown() {
        var current by mutableStateOf(state.copy(saving = true))
        show { current }

        compose.onNodeWithText("Sonucu kaydet").assertIsNotEnabled()
        compose.onNodeWithContentDescription("1. soru çözdüm").assertIsNotEnabled()

        current = state.copy(error = ExamError.SAVE)

        compose.onNodeWithText("Sonuç kaydedilemedi. İşaretlerin duruyor, yeniden dene.").assertIsDisplayed()
    }

    @Test
    fun recreationDoesNotScrollAgainForTheSameBlockedSave() {
        val many = examQuestions(30)
        var current by mutableStateOf(ExamUiState.Marking(many, (1L..20L).associateWith { true }, timeUp = false))
        val restoration = StateRestorationTester(compose)
        restoration.setContent { YanlisDefteriTheme { InlineImages { ExamMarkingScreen(current, { _, _ -> }, {}) } } }
        current = current.copy(blockedAttempts = 1)
        compose.onNodeWithContentDescription("21. soru çözdüm").assertIsDisplayed()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(0)

        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Deneme bitti").assertIsDisplayed()

        current = current.copy(blockedAttempts = 2)
        compose.onNodeWithContentDescription("21. soru çözdüm").assertIsDisplayed()
    }

    @Test
    fun recordedResultLocksMarksAndOffersOnlyRetry() {
        show { state.copy(recorded = true) }

        compose.onNodeWithText("Sonuç kaydedildi ama yarım deneme silinmedi. Yeniden dene.").assertIsDisplayed()
        compose.onNodeWithContentDescription("1. soru çözdüm").assertIsNotEnabled()
        compose.onNodeWithText("Sonucu kaydet").assertDoesNotExist()
        compose.onNodeWithText("Yeniden dene").performClick()

        assertEquals(1, saves)
    }
}
