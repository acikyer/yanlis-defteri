package com.yanlisdefteri.app.ui.results

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class ResultsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()
    private val actions = recordingActions(events)

    private fun show(state: ResultsUiState) {
        compose.setContent { YanlisDefteriTheme { ResultsScreen(state, actions) } }
    }

    @Test
    fun son01BackButtonReportsBack() {
        show(loaded(listOf(draft(1))))

        compose.onNodeWithContentDescription("Geri").performClick()

        assertEquals(listOf("back"), events)
    }

    @Test
    fun son02QuestionIsNamedByNumberAndTopicAndOpensEditor() {
        show(
            loaded(listOf(draft(7, lowQuality = true), draft(8, topic = null, labelPending = true), draft(9, topic = null))),
        )

        compose.onNodeWithText("3 soru hazır").assertIsDisplayed()
        compose.onNodeWithText("Dokunup kontrol edebilirsin").assertIsDisplayed()
        compose.onNodeWithContentDescription("Soru 2, Etiket bekliyor").assertIsDisplayed()
        compose.onNodeWithContentDescription("Soru 3, Konu yok").assertIsDisplayed()
        compose.onNodeWithText("Düşük kalite", useUnmergedTree = true).assertIsDisplayed()
        val lowQuality = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Düşük kalite")
        compose.onNodeWithContentDescription("Soru 1, Üçgenler").assert(lowQuality)
        compose.onNodeWithContentDescription("Soru 1, Üçgenler").assertHeightIsAtLeast(48.dp).performClick()

        assertEquals(listOf("edit 7"), events)
    }

    @Test
    fun son03DuplicateRowShowsTopicAndDateAndOpensFirstDuplicate() {
        show(
            loaded(listOf(draft(1), draft(2, duplicateOf = 50), draft(3, duplicateOf = 51)))
                .copy(duplicateHint = DuplicateHint("Üçgenler", LocalDate.of(2026, 12, 12))),
        )

        compose.onNodeWithText("Üçgenler, 12 Aralık’ta eklenmiş").assertExists()
        compose.onNodeWithText("2 soru defterde zaten var").performClick()

        assertEquals(listOf("duplicate 2"), events)
    }

    @Test
    fun son04RetakeReportsPhoto() {
        show(loaded(failed = listOf(failed(4, FailureReason.UNREADABLE_FILE))))

        compose.onNodeWithText("Yeniden çek").performClick()

        assertEquals(listOf("retake 4"), events)
        compose.onNodeWithText("1 fotoğraf olmadı").assertExists()
        compose.onNodeWithText("Yine de kaydet").assertDoesNotExist()
        compose.onNodeWithText("Soruları elle ayır").assertDoesNotExist()
    }

    @Test
    fun son05KeepAnywayAndSplitReportTheirOwnPhoto() {
        show(loaded(failed = listOf(failed(5, FailureReason.BLURRY))))

        compose.onNodeWithText("Fotoğraf bulanık").assertExists()
        compose.onNodeWithText("Yine de kaydet").assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithText("Soruları elle ayır").performClick()

        assertEquals(listOf("keep 5", "split 5"), events)
    }

    @Test
    fun son05KeepAnywayIsDisabledWhileThatPhotoIsBusy() {
        show(loaded(failed = listOf(failed(5))).copy(busyPhotoIds = setOf(5)))

        compose.onNodeWithText("Yine de kaydet").assertIsNotEnabled()
    }

    @Test
    fun son06SaveSendsAllDraftsAndIsDisabledWhileSaving() {
        var state by mutableStateOf(loaded(listOf(draft(1), draft(2))))
        compose.setContent { YanlisDefteriTheme { ResultsScreen(state, actions) } }

        compose.onNodeWithText("2 soruyu deftere kaydet").performClick()
        state = state.copy(saving = true)

        compose.onNodeWithText("2 soruyu deftere kaydet").assertIsNotEnabled()
        assertEquals(listOf("save [1, 2]"), events)
    }

    @Test
    fun son06SaveAsksBeforeAddingUndecidedDuplicates() {
        show(loaded(listOf(draft(1), draft(2, duplicateOf = 50))))

        compose.onNodeWithText("2 soruyu deftere kaydet").performClick()
        compose.onNodeWithText("1 soru defterde zaten var, yine de eklensin mi?").assertIsDisplayed()
        compose.onNodeWithText("Vazgeç").performClick()
        assertEquals(emptyList<String>(), events)

        compose.onNodeWithText("2 soruyu deftere kaydet").performClick()
        compose.onNodeWithText("Yine de ekle").performClick()

        assertEquals(listOf("save [1, 2]"), events)
    }

    @Test
    fun son06SaveIsDisabledWithoutReadyQuestionsAndProcessingIsNotClickable() {
        show(loaded(processing = 3))

        compose.onNodeWithText("0 soruyu deftere kaydet").assertIsNotEnabled()
        compose.onNodeWithText("3 fotoğraf daha işleniyor").assertHasNoClickAction()
    }
}
