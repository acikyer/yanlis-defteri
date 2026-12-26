package com.yanlisdefteri.app.ui.results

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.core.model.RetakeReason
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ResultsFailedRowsTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()
    private val actions = recordingActions(events)

    private fun show(state: ResultsUiState) {
        compose.setContent { YanlisDefteriTheme { ResultsScreen(state, actions) } }
    }

    @Test
    fun son04RetakeReportsPhoto() {
        show(loaded(failed = listOf(failed("4"))))

        compose.onNodeWithText("Yeniden çek").performClick()

        assertEquals(listOf("retake 4"), events)
        compose.onNodeWithText("1 fotoğraf olmadı").assertExists()
        compose.onNodeWithText("Sol kenar kesik").assertExists()
    }

    @Test
    fun son05AndSon07KeepAnywayAndSplitReportTheirOwnPhoto() {
        show(loaded(failed = listOf(failed("5", RetakeReason.Blurry))))

        compose.onNodeWithText("Fotoğraf bulanık").assertExists()
        compose.onNodeWithText("Yeniden dene").assertDoesNotExist()
        compose.onNodeWithText("Yine de kaydet").assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithText("Soruları elle ayır").performClick()

        assertEquals(listOf("keep 5", "split 5"), events)
    }

    @Test
    fun processingFailureOffersRetryInsteadOfKeepAnyway() {
        show(loaded(failed = listOf(failed("6", reason = null))))

        compose.onNodeWithText("İşlenemedi").assertExists()
        compose.onNodeWithText("Yine de kaydet").assertDoesNotExist()
        compose.onNodeWithText("Yeniden dene").assertHeightIsAtLeast(48.dp).performClick()

        assertEquals(listOf("retryPhoto 6"), events)
    }

    @Test
    fun deletingAPhotoNeedsConfirmation() {
        show(loaded(failed = listOf(failed("7"))))

        compose.onNodeWithText("Fotoğrafı sil").assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithText("Vazgeç").performClick()
        compose.onNodeWithText("Sil").assertDoesNotExist()
        assertEquals(emptyList<String>(), events)

        compose.onNodeWithText("Fotoğrafı sil").performClick()
        compose.onNodeWithText("Sil").performClick()

        assertEquals(listOf("discardPhoto 7"), events)
    }

    @Test
    fun son05KeepAnywayIsDisabledWhileThatPhotoIsBusy() {
        show(loaded(failed = listOf(failed("5"))).copy(busyPhotoIds = setOf("5")))

        compose.onNodeWithText("Yine de kaydet").assertIsNotEnabled()
        compose.onNodeWithText("Fotoğrafı sil").assertIsNotEnabled()
    }
}
