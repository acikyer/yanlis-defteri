package com.yanlisdefteri.app.ui.notebook

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.TODAY
import com.yanlisdefteri.app.testing.testCurriculum
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions")
class BulkTeacherScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val all = drawnSamples()
    private var status by mutableStateOf(BulkStatus.IDLE)
    private val events = mutableListOf<String>()
    private var patch: TagPatch? = null

    @androidx.compose.runtime.Composable
    private fun Bulk() = BulkTagScreen(all.take(3), all, testCurriculum, status, { patch = it }, { events.add("back") })

    private fun click(text: String) = compose.onNodeWithText(text).performClick()

    private fun scrollClick(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    @Test
    fun onlyTouchedFieldsEndUpInThePatch() {
        compose.show { Bulk() }
        compose.onNodeWithText("3 soruyu etiketle").assertIsDisplayed()
        compose.onNodeWithText("3 soruya uygula").assertIsNotEnabled()
        compose.onNodeWithText("Konu").assertDoesNotExist()

        click("Matematik")
        compose.onNodeWithText("Matematik").assertIsSelected()
        scrollClick("Konu")
        click("Üslü İfadeler")
        scrollClick("Kitap")
        compose.onNode(hasSetTextAction()).performTextReplacement("  Yeni kitap ")
        click("Tamam")
        scrollClick("Test")
        compose.onNode(hasSetTextAction()).performTextReplacement("Deneme 3")
        click("Tamam")
        scrollClick("Süre")
        click("3 soruya uygula")

        assertEquals(TagPatch(Subject.MATH, "Üslü İfadeler", "Yeni kitap", "Deneme 3", MistakeReason.TIME), patch)
    }

    @Test
    fun undoingEveryChoiceDisablesApplyAgain() {
        compose.show { Bulk() }

        scrollClick("Süre")
        compose.onNodeWithText("3 soruya uygula").assertIsEnabled()
        scrollClick("Süre")
        compose.onNodeWithText("3 soruya uygula").assertIsNotEnabled()
        scrollClick("Kitap")
        click("Tamam")
        compose.onNodeWithText("3 soruya uygula").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Geri").performClick()

        assertEquals(listOf("back"), events)
    }

    @Test
    fun savingDisablesAndFailureKeepsChoices() {
        compose.show { Bulk() }
        scrollClick("Süre")

        status = BulkStatus.SAVING
        compose.onNodeWithText("3 soruya uygula").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Geri").assertIsNotEnabled()
        status = BulkStatus.FAILED

        compose.onNodeWithText("Etiketler kaydedilemedi. Tekrar dene.").assertIsDisplayed()
        compose.onNodeWithText("Süre").assertIsSelected()
        compose.onNodeWithText("3 soruya uygula").assertIsEnabled()
    }

    @Test
    fun bulkScreenshots() = compose.capture("bulk") { Bulk() }

    private val teacher =
        TeacherActions(
            onBack = { events.add("back") },
            onOpenQuestion = { events.add("open $it") },
            onAsked = { events.add("asked $it") },
            onUndo = { events.add("undo") },
            onDismissUndo = {},
            onDismissError = {},
            onSendAsPdf = { events.add("pdf $it") },
            onRetry = { events.add("retry") },
        )

    private fun teacherState(undoId: String? = null) = TeacherUiState.Ready(all.filter { it.askTeacher }, TODAY, undoId)

    @Test
    fun teacherRowsAndButtonsReportEvents() {
        compose.show { TeacherListScreen(teacherState(undoId = "9"), teacher) }
        compose.onNodeWithText("2 soru bekliyor").assertIsDisplayed()
        compose.onNodeWithText("Fen, 23 Aralık").assertIsDisplayed()

        click("Basınç")
        compose.onAllNodesWithText("Soruldu").onFirst().performClick()
        click("Geri al")
        click("2 soruyu PDF yapıp gönder")
        compose.onNodeWithContentDescription("Geri").performClick()

        assertEquals(listOf("open 3", "asked 1", "undo", "pdf [1, 3]", "back"), events)
    }

    @Test
    fun teacherEmptyLoadingAndError() {
        var state by mutableStateOf<TeacherUiState>(TeacherUiState.Loading)
        compose.show { TeacherListScreen(state, teacher) }
        compose.onNodeWithContentDescription("Yükleniyor").assertIsDisplayed()
        compose.onNodeWithText("Bekleyen soru yok").assertDoesNotExist()

        state = TeacherUiState.Failed
        click("Tekrar dene")
        state = TeacherUiState.Ready(emptyList(), TODAY)

        compose.onNodeWithText("Bekleyen soru yok").assertIsDisplayed()
        compose.onNodeWithText("0 soruyu PDF yapıp gönder").assertDoesNotExist()
        assertEquals(listOf("retry"), events)
    }

    @Test
    fun teacherScreenshots() = compose.capture("teacher") { TeacherListScreen(teacherState(undoId = "1"), teacher) }

    @Test
    fun aSecondAskedRestartsTheUndoBarTime() {
        var undoId by mutableStateOf("1")
        compose.mainClock.autoAdvance = false
        compose.show { TeacherListScreen(teacherState(undoId), teacher.copy(onDismissUndo = { events.add("gone") })) }
        compose.mainClock.advanceTimeBy(4_000)

        compose.runOnIdle { undoId = "3" }
        compose.waitForIdle()
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(4_000)
        assertEquals(emptyList<String>(), events)
        compose.mainClock.advanceTimeBy(3_000)

        assertEquals(listOf("gone"), events)
    }
}
