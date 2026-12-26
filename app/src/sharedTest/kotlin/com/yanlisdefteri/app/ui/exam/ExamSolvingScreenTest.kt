package com.yanlisdefteri.app.ui.exam

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.exam.ExamError
import com.yanlisdefteri.app.exam.ExamUiState
import com.yanlisdefteri.app.testing.SmallScreenLargeFont
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.testing.examQuestions
import com.yanlisdefteri.app.testing.questionImage
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.core.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExamSolvingScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val selected = mutableListOf<Int>()
    private var finished = 0

    private fun solving(
        position: Int = 4,
        count: Int = 10,
    ) = ExamUiState.Solving(Subject.MATH, examQuestions(count, questionImage(4)), position, 18 * 60L + 24, 30)

    private fun show(state: () -> ExamUiState.Solving) =
        compose.setContent {
            YanlisDefteriTheme { ExamSolvingScreen(state(), { selected.add(it) }, { finished++ }) }
        }

    @Test
    fun largeFontOnSmallScreenKeepsButtonsVisible() {
        val state = solving()
        compose.setContent { SmallScreenLargeFont { ExamSolvingScreen(state, {}, {}) } }

        listOf("Bitir", "Önceki", "Sonraki soru").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNodeWithContentDescription("5. soru").assertIsDisplayed()
        compose.onNodeWithText("Soru 5").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun showsQuestionAndMovesWithButtonsAndNumbers() {
        val state = solving()
        compose.captureScreen(
            "exam-solving",
            ready = {
                compose.onAllNodes(hasContentDescription("5. sorunun fotoğrafı")).fetchSemanticsNodes().isNotEmpty()
            },
        ) { ExamSolvingScreen(state, { selected.add(it) }, { finished++ }) }

        compose.onNodeWithText("Matematik denemesi").assertIsDisplayed()
        compose.onNodeWithContentDescription("18 dakika kaldı, 30 dakikadan").assertIsDisplayed()
        compose.onNodeWithText("Soru 5").assertIsDisplayed()
        compose
            .onNodeWithContentDescription("5. soru")
            .assertIsSelected()
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
        compose.onNodeWithContentDescription("3. soru").performClick()
        compose.onNodeWithText("Önceki").performClick()
        compose.onNodeWithText("Sonraki soru").performClick()

        assertEquals(listOf(2, 3, 5), selected)
    }

    @Test
    fun endsDisableArrowsAndSelectedNumberScrollsIntoView() {
        var state by mutableStateOf(solving(position = 0, count = 25))
        show { state }

        compose.onNodeWithText("Önceki").assertIsNotEnabled()
        compose.onNodeWithText("Sonraki soru").assertIsEnabled()

        state = state.copy(position = 24)

        compose.onNodeWithText("Sonraki soru").assertIsNotEnabled()
        compose.onNodeWithContentDescription("25. soru").assertIsDisplayed().assertIsSelected()
    }

    @Test
    fun finishAsksFirstAndCanContinue() {
        val state = solving()
        show { state }

        compose.onNodeWithText("Bitir").performClick()
        compose.onNodeWithText("Denemeyi bitir?").assertIsDisplayed()
        compose.onNodeWithText("Devam et").performClick()
        compose.onNodeWithText("Denemeyi bitir?").assertDoesNotExist()
        assertEquals(0, finished)

        compose.onNodeWithText("Bitir").performClick()
        compose.onNodeWithText("Denemeyi bitir").performClick()
        assertEquals(1, finished)
    }

    @Test
    fun screenStaysOnOnlyWhileSolvingAndStoreErrorIsShown() {
        var visible by mutableStateOf(true)
        var keepOn = false
        val state = solving().copy(error = ExamError.STORE)
        var view: android.view.View? = null
        compose.setContent {
            view = LocalView.current
            YanlisDefteriTheme { Content(visible, state) }
        }
        compose.runOnIdle { keepOn = view?.keepScreenOn == true }
        assertTrue(keepOn)
        compose.onNodeWithText("Deneme telefona yazılamadı. Boş alanı denetle.").assertIsDisplayed()

        visible = false
        compose.runOnIdle { keepOn = view?.keepScreenOn == true }
        assertFalse(keepOn)
    }

    @Composable
    private fun Content(
        visible: Boolean,
        state: ExamUiState.Solving,
    ) {
        if (visible) ExamSolvingScreen(state, {}, {})
    }
}
