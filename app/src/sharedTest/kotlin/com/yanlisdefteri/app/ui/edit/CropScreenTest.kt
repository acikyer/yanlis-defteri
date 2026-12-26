package com.yanlisdefteri.app.ui.edit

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
import org.junit.Assert.assertEquals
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
    fun kir01CloseWithChangesAsksFirst() {
        show()
        compose.onNodeWithText("Çerçeve ekle").performClick()
        compose.onNodeWithContentDescription("Kapat").performClick()
        assertTrue(events.isEmpty())
        compose.onNodeWithText("Kaydetmeden çık").performClick()

        assertEquals(listOf("close"), events)
        assertTrue(gateway.splits.isEmpty())
    }

    @Test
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
        assertEquals(listOf("Büyüt", "Küçült", "Sola taşı", "Sağa taşı", "Yukarı taşı", "Aşağı taşı"), actions.map { it.label })

        compose.runOnUiThread { actions[1].action() }
        compose.waitForIdle()

        assertTrue(draft().frames[0].box.width < before.width)
        compose.onNodeWithContentDescription("Geri al").assertIsEnabled()
    }
}
