package com.yanlisdefteri.app.ui.edit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CropDraftTest {
    private val top = CropFrame(1, CropBox(0.1f, 0.1f, 0.9f, 0.3f))
    private val bottom = CropFrame(2, CropBox(0.1f, 0.5f, 0.9f, 0.7f))
    private val draft = CropDraft.of(listOf(bottom, top), questionId = 2)

    @Test
    fun startsSortedWithRequestedQuestionSelected() {
        assertEquals(listOf(1L, 2L), draft.frames.map { it.questionId })
        assertEquals(2L, draft.frames.first { it.key == draft.selected }.questionId)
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
}
