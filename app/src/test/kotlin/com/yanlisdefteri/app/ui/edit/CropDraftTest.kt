package com.yanlisdefteri.app.ui.edit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CropDraftTest {
    private val top = CropFrame("1", CropBox(0.1f, 0.1f, 0.9f, 0.3f))
    private val bottom = CropFrame("2", CropBox(0.1f, 0.5f, 0.9f, 0.7f))
    private val draft = CropDraft.of(listOf(bottom, top), questionId = "2")

    @Test
    fun startsSortedWithRequestedQuestionSelected() {
        assertEquals(listOf("1", "2"), draft.frames.map { it.questionId })
        assertEquals("2", draft.frames.first { it.key == draft.selected }.questionId)
    }

    @Test
    fun manyMovesInOneDragAreOneUndoStepAndReorderOnRelease() {
        val key = draft.frames.first().key
        val dragging =
            draft
                .startDrag(key)
                .drag { it.moved(0f, 0.3f) }
                .drag { it.moved(0f, 0.6f) }
        assertEquals(key, dragging.frames.first().key)

        val dropped = dragging.endDrag()

        assertEquals(key, dropped.frames.last().key)
        assertEquals(1, dropped.history.size)
        assertEquals(draft.frames, dropped.undo().frames)
    }

    @Test
    fun dragThatChangesNothingLeavesNoUndoStep() {
        assertTrue(
            draft
                .startDrag(draft.selected)
                .endDrag()
                .history
                .isEmpty(),
        )
    }

    @Test
    fun newFrameAfterDeleteGetsUnusedKey() {
        val added = draft.delete().add()

        assertTrue(added.selected !in draft.frames.map { it.key })
        assertEquals(draft.frames, added.undo().undo().frames)
    }

    @Test
    fun photoWithoutFramesStillHasOne() {
        assertEquals(1, CropDraft.of(emptyList(), null).frames.size)
    }

    @Test
    fun addDeleteAndUndoDuringDragCloseTheOpenStepFirst() {
        val dragging = draft.startDrag(draft.selected).drag { it.moved(0f, 0.1f) }
        val dropped = dragging.endDrag()

        listOf(dragging.add(), dragging.delete()).forEach { changed ->
            assertNull(changed.dragOrigin)
            assertEquals(2, changed.history.size)
            assertEquals(dropped.frames, changed.undo().frames)
        }
        assertEquals(draft.frames, dragging.undo().frames)
    }

    @Test
    fun startingAnotherDragKeepsThePreviousOneUndoable() {
        val first = draft.startDrag(draft.selected).drag { it.moved(0f, 0.1f) }

        val second = first.startDrag(draft.frames.first().key)

        assertEquals(1, second.history.size)
        assertEquals(draft.frames, second.endDrag().undo().frames)
    }

    @Test
    fun draggingARemovedFrameDoesNothing() {
        val added = draft.add()

        listOf(added.delete(), added.undo()).forEach { removed ->
            val dragged = removed.startDrag(added.selected).drag { it.moved(0f, 0.1f) }

            assertEquals(removed, dragged)
            assertEquals(removed, removed.change(added.selected) { it.moved(0f, 0.1f) })
        }
    }

    @Test
    fun historyKeepsLastTwentySteps() {
        val moved =
            (1..25).fold(draft) { current, step ->
                current.change(current.selected) { it.moved(0f, if (step % 2 == 0) -0.01f else 0.01f) }
            }

        assertEquals(20, moved.history.size)
    }
}
