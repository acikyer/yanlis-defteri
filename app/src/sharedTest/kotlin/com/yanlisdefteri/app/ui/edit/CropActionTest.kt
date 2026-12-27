package com.yanlisdefteri.app.ui.edit

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.captureScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@Suppress("TooManyFunctions") // Her test bir ekran davranışıdır.
@RunWith(AndroidJUnit4::class)
class CropActionTest : CropScreenFixture() {
    @Test
    @Covers("KIR-04")
    fun kir04AddSelectsNewFrameAndRaisesCount() {
        show()
        compose.onNodeWithText("Çerçeve ekle").performClick()

        compose.onNodeWithText("4 soruyu ayrı ayrı kes").assertExists()
        val selected =
            compose.onNodeWithContentDescription("${draft().frames.indexOfFirst { it.key == draft().selected } + 1}. çerçeve")
        selected.assertIsSelected()
        assertEquals(null, draft().frames.first { it.key == draft().selected }.questionId)
    }

    @Test
    @Covers("KIR-05")
    fun kir05DeleteRemovesSelectedAndStopsAtOne() {
        show()
        val selected = draft().selected
        compose.onNodeWithText("Çerçeveyi sil").performClick()
        assertEquals(2, draft().frames.size)
        assertTrue(draft().frames.none { it.key == selected })
        frame(3).assertDoesNotExist()
        compose.onNodeWithText("Çerçeveyi sil").performClick()

        compose.onNodeWithText("Çerçeveyi sil").assertIsNotEnabled()
        compose.onNodeWithText("1 soruyu kes").assertExists()
    }

    @Test
    @Covers("KIR-12")
    fun kir12RetryReadsThePhotoAgain() {
        gateway.failLoad = true
        show()
        compose.onNodeWithText("Açılamadı").assertExists()
        gateway.failLoad = false

        compose.onNodeWithText("Yeniden dene").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Açılamadı").assertDoesNotExist()
        compose.onNodeWithText("3 soruyu ayrı ayrı kes").assertExists()
    }

    @Test
    fun kir06SplitSendsEveryFrameAndOpensResults() {
        show()
        compose.onNodeWithText("3 soruyu ayrı ayrı kes").performClick()
        compose.waitForIdle()

        assertEquals(listOf(THREE_FRAMES), gateway.splits)
        assertEquals(listOf("split"), events)
    }

    @Test
    fun kir06DeletingSavedQuestionNeedsConfirmation() {
        show(questionId = "2")
        frame(2).assertIsSelected()
        compose.onNodeWithText("Çerçeveyi sil").performClick()
        compose.onNodeWithText("2 soruyu ayrı ayrı kes").performClick()
        compose.onNodeWithText("1 soru silinecek").assertExists()
        assertTrue(gateway.splits.isEmpty())

        compose.onNodeWithText("Sil ve kes").performClick()
        compose.waitForIdle()

        assertEquals(listOf("1", null), gateway.splits.single().map { it.questionId })
    }

    @Test
    fun frameDeletedWhileHeldIgnoresTheDrag() {
        show()
        val held = frame(1).fetchSemanticsNode().boundsInRoot.center
        compose.onRoot().performTouchInput { down(held) }
        compose.runOnIdle { viewModel.onEvent(CropEvent.Edit(CropDraft::delete)) }
        compose.waitForIdle()
        val left = draft()

        compose.onRoot().performTouchInput {
            moveBy(Offset(0f, 120f))
            up()
        }
        compose.waitForIdle()

        assertEquals(left, draft())
    }

    @Test
    fun failedSplitKeepsFramesAndExplains() {
        gateway.failSave = true
        show()
        compose.onNodeWithText("3 soruyu ayrı ayrı kes").performClick()

        compose.onNodeWithText("Kesilemedi", substring = true).assertExists()
        compose.onNodeWithText("3 soruyu ayrı ayrı kes").assertIsEnabled()
        assertTrue(events.isEmpty())
    }

    @Test
    fun staleSplitExplainsAndStays() {
        gateway.stale = true
        show()
        compose.onNodeWithText("3 soruyu ayrı ayrı kes").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Sorular bu arada hazırlandı", substring = true).assertExists()
        assertTrue(events.isEmpty())
    }

    @Test
    fun missingPhotoSaysSo() {
        gateway.cropSource = null
        show()

        compose.onNodeWithText("Fotoğraf bulunamadı").assertExists()
        compose.onNodeWithContentDescription("Kapat").performClick()
        assertEquals(listOf("close"), events)
    }

    @Test
    fun frameDescriptionsAreNumberedTopDown() {
        gateway.cropSource = CropSource(pageImage(), THREE_FRAMES.reversed())
        show()

        val tops = (1..3).map { frame(it).fetchSemanticsNode().positionInRoot.y }

        assertEquals(tops.sorted(), tops)
    }

    @Test
    fun captureCrop() {
        val state = CropUiState.Ready(pageImage(), THREE_FRAMES, CropDraft.of(THREE_FRAMES, "2"))
        compose.captureScreen("crop") { CropScreen(state, {}) }
    }
}
