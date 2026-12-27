package com.yanlisdefteri.app.ui.edit

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CropScreenTest : CropScreenFixture() {
    @Test
    fun kir01CloseLeavesWithoutSaving() {
        show()
        compose.onNodeWithContentDescription("Kapat").performClick()

        assertEquals(listOf("close"), events)
        assertTrue(gateway.splits.isEmpty())
    }

    @Test
    @Covers("KIR-10", "KIR-11")
    fun kir01CloseWithChangesAsksFirst() {
        show()
        compose.onNodeWithText("Çerçeve ekle").performClick()
        val changed = draft().frames
        compose.onNodeWithContentDescription("Kapat").performClick()
        assertTrue(events.isEmpty())
        compose.onNodeWithText("Düzeltmeye devam et").performClick()

        compose.onNodeWithText("Düzeltmeye devam et").assertDoesNotExist()
        assertEquals(changed, draft().frames)
        assertTrue(events.isEmpty())

        compose.onNodeWithContentDescription("Kapat").performClick()
        compose.onNodeWithText("Kaydetmeden çık").performClick()

        assertEquals(listOf("close"), events)
        assertTrue(gateway.splits.isEmpty())
    }

    @Test
    @Covers("KIR-02")
    fun kir02UndoRevertsOneDragAtATime() {
        show()
        compose.onNodeWithContentDescription("Geri al").assertIsNotEnabled()
        val original = draft().frames
        dragBottomRight(1, -120f, -40f)
        val once = draft().frames
        dragBottomRight(1, -60f, -20f)

        compose.onNodeWithContentDescription("Geri al").performClick()
        assertEquals(once, draft().frames)
        compose.onNodeWithContentDescription("Geri al").performClick()
        assertEquals(original, draft().frames)
        compose.onNodeWithContentDescription("Geri al").assertIsNotEnabled()
    }

    @Test
    @Covers("KIR-03")
    fun kir03TapSelectsAndCornerResizesInsidePhoto() {
        show()
        frame(1).assertIsSelected()
        frame(2).assertIsNotSelected().performClick().assertIsSelected()
        val before = draft().frames[1].box

        dragBottomRight(2, 4000f, 4000f)

        val after = draft().frames[1].box
        assertEquals(1f, after.right, 0.001f)
        assertEquals(1f, after.bottom, 0.001f)
        assertEquals(before.left, after.left, 0.001f)
    }

    @Test
    fun kir03DraggingInsideMovesWithoutResizing() {
        show()
        val before = draft().frames[0].box
        frame(1).performTouchInput { swipe(center, center.copy(y = center.y - 4000f)) }
        compose.waitForIdle()

        val after = draft().frames[0].box
        assertEquals(0f, after.top, 0.001f)
        assertEquals(before.height, after.height, 0.001f)
    }

    @Test
    fun kir03ScreenReaderActionsChangeTheFrame() {
        show()
        val before = draft().frames[0].box
        val actions = frame(1).fetchSemanticsNode().config[SemanticsActions.CustomActions]
        val sizes = listOf("Büyüt", "Küçült", "Genişlet", "Daralt", "Uzat", "Kısalt")
        assertEquals(sizes + listOf("Sola taşı", "Sağa taşı", "Yukarı taşı", "Aşağı taşı"), actions.map { it.label })

        compose.runOnUiThread { actions[1].action() }
        compose.waitForIdle()

        assertTrue(draft().frames[0].box.width < before.width)
        compose.onNodeWithContentDescription("Geri al").assertIsEnabled()

        val shrunk = draft().frames[0].box
        compose.runOnUiThread { actions[3].action() }
        compose.waitForIdle()
        val narrowed = draft().frames[0].box
        assertTrue(narrowed.width < shrunk.width)
        assertEquals(shrunk.height, narrowed.height, 0.001f)
    }

    @Test
    fun kir01SystemBackAsksBeforeDroppingChanges() {
        show()
        compose.onNodeWithText("Çerçeve ekle").performClick()
        compose.waitForIdle()
        compose.runOnUiThread { host.pressBack() }
        compose.waitForIdle()

        compose.onNodeWithText("Kaydetmeden çık").assertExists()
        assertTrue(events.isEmpty())
    }

    @Test
    fun kir01PhotoWithoutFramesClosesWithoutAsking() {
        gateway.cropSource = CropSource(pageImage(), emptyList())
        show()
        compose.onNodeWithContentDescription("Kapat").performClick()

        assertEquals(listOf("close"), events)
    }

    @Test
    fun kir03FirstDragAfterFailedSplitIsKept() {
        gateway.failSave = true
        show()
        compose.onNodeWithText("3 soruyu ayrı ayrı kes").performClick()
        compose.onNodeWithText("Kesilemedi", substring = true).assertExists()
        val before = draft().frames[0].box

        dragBottomRight(1, -120f, -40f)

        compose.onNodeWithText("Kesilemedi", substring = true).assertDoesNotExist()
        assertTrue(draft().frames[0].box.width < before.width)
    }

    @Test
    fun kir02CancelledDragCanStillBeUndone() {
        show()
        val original = draft().frames
        frame(1).performTouchInput {
            down(center)
            moveBy(Offset(0f, 200f))
        }
        compose.waitForIdle()

        compose.runOnUiThread { host.fontScale = 1.1f }
        compose.waitForIdle()

        assertNull(draft().dragOrigin)
        assertEquals(original, draft().undo().frames)
        assertEquals(1, draft().history.size)
    }
}
