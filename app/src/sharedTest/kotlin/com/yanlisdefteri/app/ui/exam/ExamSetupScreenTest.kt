package com.yanlisdefteri.app.ui.exam

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.exam.ExamSetupState
import com.yanlisdefteri.app.exam.SetupError
import com.yanlisdefteri.app.testing.SmallScreenLargeFont
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.core.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val START = "Denemeyi başlat"

@RunWith(AndroidJUnit4::class)
class ExamSetupScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val ready = ExamSetupState(loading = false, available = 21, count = 10, minutes = 30)
    private val events = mutableListOf<String>()

    private fun screen(state: ExamSetupState): @Composable () -> Unit =
        {
            ExamSetupScreen(
                state = state,
                onBack = { events.add("back") },
                onSubject = { events.add("subject $it") },
                onCount = { events.add("count $it") },
                onMinutes = { events.add("minutes $it") },
                onStart = { events.add("start") },
                onRetry = { events.add("retry") },
            )
        }

    private fun show(state: ExamSetupState) = compose.setContent { YanlisDefteriTheme { screen(state)() } }

    @Test
    fun showsValuesAndReportsEveryButton() {
        compose.captureScreen("exam-setup", content = screen(ready))

        compose.onNodeWithText("Süreli deneme").assertIsDisplayed()
        compose.onNodeWithText("Defterde 21 var").assertIsDisplayed()
        compose.onNodeWithText("Soru başına 3 dk").assertIsDisplayed()
        compose.onNodeWithText("30:00").assertIsDisplayed()
        compose.onNodeWithText("Matematik").assertIsSelected()
        compose.onNodeWithContentDescription("Geri").performClick()
        compose.onNodeWithText("Fen").performClick()
        val decrease = compose.onAllNodesWithContentDescription("Azalt")
        val increase = compose.onAllNodesWithContentDescription("Artır")
        decrease[0].performClick()
        increase[0].performClick()
        decrease[1].performClick()
        increase[1].performClick()
        compose.onNodeWithText(START).assertIsEnabled().performClick()

        assertEquals(
            listOf("back", "subject ${Subject.SCIENCE}", "count 9", "count 11", "minutes 25", "minutes 35", "start"),
            events,
        )
    }

    @Test
    fun ratioFollowsRealValuesWithTurkishComma() {
        show(ready.copy(count = 4, minutes = 10))

        compose.onNodeWithText("Soru başına 2,5 dk").assertIsDisplayed()
    }

    @Test
    fun limitsDisableSteppers() {
        show(ready.copy(available = 1, count = 1, minutes = 180))

        compose.onAllNodesWithContentDescription("Azalt")[0].assertIsNotEnabled()
        compose.onAllNodesWithContentDescription("Artır")[0].assertIsNotEnabled()
        compose.onAllNodesWithContentDescription("Artır")[1].assertIsNotEnabled()
        compose.onNodeWithText("180:00").assertExists()
    }

    @Test
    fun emptySubjectDisablesEverythingAndSaysWhy() {
        show(ready.copy(available = 0, count = 0, minutes = 0))

        compose.onNodeWithText("Defterde 0 var").assertIsDisplayed()
        compose.onNodeWithText("Bu derste kayıtlı soru yok. Önce deftere soru ekle.").assertIsDisplayed()
        compose.onNodeWithText(START).assertIsNotEnabled()
        for (stepper in 0..1) {
            compose.onAllNodesWithContentDescription("Azalt")[stepper].assertIsNotEnabled()
            compose.onAllNodesWithContentDescription("Artır")[stepper].assertIsNotEnabled()
        }
    }

    @Test
    fun loadErrorOffersRetryAndStartingBlocksSecondTap() {
        var state by mutableStateOf(ExamSetupState(loading = false, error = SetupError.LOAD))
        compose.setContent { YanlisDefteriTheme { screen(state)() } }

        compose.onNodeWithText("Defter okunamadı.").assertIsDisplayed()
        compose.onNodeWithText("Yeniden dene").performClick()
        assertEquals(listOf("retry"), events)

        state = ready.copy(starting = true)
        compose.onNodeWithText(START).assertIsNotEnabled()
        state = ready.copy(error = SetupError.START)
        compose.onNodeWithText("Deneme başlatılamadı.").assertIsDisplayed()
    }

    @Test
    fun largeFontKeepsStartVisibleAndContentScrolls() {
        compose.setContent { SmallScreenLargeFont(screen(ready)) }

        compose.onNodeWithText(START).assertIsDisplayed()
        compose.onNodeWithText("30:00").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Artır").assertCountEquals(2)
    }

    @Test
    fun longestTimeFitsSmallScreenWithLargeFont() {
        var state by mutableStateOf(ready)
        compose.setContent { SmallScreenLargeFont { screen(state)() } }

        listOf(30 to "30:00", 90 to "90:00", 180 to "180:00").forEach { (minutes, time) ->
            state = ready.copy(minutes = minutes)
            compose.assertTimeFits(time)
        }
    }
}

private fun ComposeContentTestRule.assertTimeFits(time: String) {
    val layouts = mutableListOf<TextLayoutResult>()
    onNodeWithText(time, useUnmergedTree = true)
        .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
    val layout = layouts.single()
    assertFalse("$time taşıyor", layout.hasVisualOverflow)
    assertEquals("$time eksik çizildi", time.length, layout.getLineEnd(0, visibleEnd = true))
}
