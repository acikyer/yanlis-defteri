package com.yanlisdefteri.app.ui.pdf

import android.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.testing.drawPaper
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private fun state(selected: Set<Int> = emptySet()) =
    PdfPagesUiState(loading = false, name = "deneme-3.pdf", pageCount = 12, selected = selected)

@RunWith(AndroidJUnit4::class)
class PdfPagesContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    private fun show(
        state: PdfPagesUiState,
        name: String = "pdf",
        readable: Boolean = true,
    ) {
        compose.captureScreen(name) {
            PdfPagesContent(
                state = state,
                loadPreview = { page, _ -> if (readable) drawPaper(250, 354, page, desk = Color.WHITE) else null },
                onBack = { events += "back" },
                onPickAnother = { events += "another" },
                onToggle = { events += "toggle $it" },
                onSubmit = { events += "submit" },
            )
        }
    }

    @Test
    fun showsFileNameInstructionAndSelection() {
        show(state(setOf(1, 2)), name = "pdf-selected")

        compose.onNodeWithText("PDF’ten al").assertIsDisplayed()
        compose.onNodeWithText("deneme-3.pdf, 12 sayfa").assertIsDisplayed()
        compose.onNodeWithText("Yanlış yaptığın soruların sayfalarını seç.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Sayfa 1").assertIsOff()
        compose.onNodeWithContentDescription("Sayfa 2").assertIsOn()
        compose.onNodeWithText("2 sayfadaki soruları ayır").assertIsEnabled()
    }

    @Test
    fun everyButtonReportsItsEvent() {
        show(state(setOf(0)))

        compose.onNodeWithContentDescription("Geri").performClick()
        compose.onNodeWithContentDescription("Sayfa 2").performClick()
        compose.onNodeWithText("1 sayfadaki soruları ayır").performClick()

        assertEquals(listOf("back", "toggle 1", "submit"), events)
    }

    @Test
    fun nothingSelectedDisablesSubmit() {
        show(state())

        compose.onNodeWithText("0 sayfadaki soruları ayır").assertIsNotEnabled()
    }

    @Test
    fun preparingShowsProgressAndLocksPages() {
        show(state(setOf(0, 1)).copy(import = PdfImport.Preparing(1, 2)), name = "pdf-preparing")

        compose.onNodeWithText("1 / 2 sayfa hazırlanıyor").assertIsDisplayed()
        compose.onNodeWithText("2 sayfadaki soruları ayır").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Sayfa 1").assertIsNotEnabled()
    }

    @Test
    fun addingShowsProgress() {
        show(state(setOf(0)).copy(import = PdfImport.Adding))

        compose.onNodeWithText("Sayfalar ekleniyor").assertIsDisplayed()
        compose.onNodeWithText("1 sayfadaki soruları ayır").assertIsNotEnabled()
    }

    @Test
    fun preparingFailureIsExplained() {
        show(state(setOf(0)).copy(failure = PdfFailure.NOT_PREPARED), name = "pdf-failed")

        compose.onNodeWithText("Sayfalar hazırlanamadı. Telefonda yer açıp yeniden dene.").assertIsDisplayed()
        compose.onNodeWithText("1 sayfadaki soruları ayır").assertIsEnabled()
    }

    @Test
    fun unreadablePagesAreExplained() {
        show(state(setOf(0)).copy(failure = PdfFailure.ALL_UNREADABLE))

        compose.onNodeWithText("Sayfalar okunamadı. Başka sayfa ya da PDF seç.").assertIsDisplayed()
    }

    @Test
    fun missingPreviewSaysSo() {
        show(state(), name = "pdf-no-preview", readable = false)

        compose.onAllNodesWithText("Önizleme açılamadı", useUnmergedTree = true).onFirst().assertIsDisplayed()
    }

    @Test
    fun loadingIsAnnounced() {
        show(PdfPagesUiState(), name = "pdf-loading")

        compose.onNodeWithText("PDF açılıyor").assertIsDisplayed()
    }
}
