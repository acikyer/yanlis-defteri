package com.yanlisdefteri.app.ui.edit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CropGeometryTest {
    private val box = CropBox(0.2f, 0.2f, 0.6f, 0.5f)

    private fun assertBox(
        expected: CropBox,
        actual: CropBox,
    ) {
        assertEquals(expected.left, actual.left, TOLERANCE)
        assertEquals(expected.top, actual.top, TOLERANCE)
        assertEquals(expected.right, actual.right, TOLERANCE)
        assertEquals(expected.bottom, actual.bottom, TOLERANCE)
    }

    @Test
    fun moveStopsAtPhotoEdges() {
        assertBox(CropBox(0f, 0.7f, 0.4f, 1f), box.moved(-1f, 1f))
        assertBox(CropBox(0.3f, 0.1f, 0.7f, 0.4f), box.moved(0.1f, -0.1f))
    }

    @Test
    fun resizeStaysInsideAndAboveMinimum() {
        assertBox(CropBox(0f, 0f, 0.6f, 0.5f), box.resized(Corner.TOP_LEFT, -1f, -1f))
        assertBox(CropBox(0.2f, 0.2f, 0.2f + MIN_BOX, 0.2f + MIN_BOX), box.resized(Corner.BOTTOM_RIGHT, -1f, -1f))
        assertBox(CropBox(0.6f - MIN_BOX, 0.2f, 0.6f, 1f), box.resized(Corner.BOTTOM_LEFT, 1f, 1f))
    }

    @Test
    fun growKeepsInsideAndShrinkKeepsMinimum() {
        assertBox(CropBox(0f, 0f, 1f, 1f), box.grown(1f))
        assertBox(CropBox(0f, 0f, 0.2f, 0.2f), CropBox(0f, 0f, 0.1f, 0.1f).grown(0.05f))
        assertEquals(MIN_BOX, box.grown(-1f).width, TOLERANCE)
    }

    @Test
    fun newFrameGoesToEmptyArea() {
        val taken = listOf(CropBox(0f, 0f, 1f, 0.5f))

        val added = freeBox(taken)

        assertTrue(added.top >= 0.5f)
        assertTrue(added.bottom <= 1f)
    }

    @Test
    fun newFrameFallsBackToCentreWhenPhotoIsFull() {
        assertBox(CropBox(0.25f, 0.4f, 0.75f, 0.6f), freeBox(listOf(CropBox(0f, 0f, 1f, 1f))))
    }

    @Test
    fun framesAddedToFullPhotoNeverCoverEachOtherExactly() {
        val full = CropBox(0f, 0f, 1f, 1f)
        val added = (1..10).fold(listOf(full)) { taken, _ -> taken + freeBox(taken) }

        assertEquals(added.size, added.map { it.left to it.top }.toSet().size)
    }

    @Test
    fun selectedFrameWinsOverlapUnlessTouchIsOnAFrameInsideIt() {
        val first = CropBox(0.1f, 0.1f, 0.6f, 0.6f)
        val shifted = CropBox(0.15f, 0.15f, 0.62f, 0.62f)
        val inner = CropBox(0.2f, 0.2f, 0.3f, 0.3f)

        assertEquals(first, pickFrame(listOf(shifted, first), first) { it })
        assertEquals(shifted, pickFrame(listOf(shifted, first), shifted) { it })
        assertEquals(inner, pickFrame(listOf(first, inner), first) { it })
        assertEquals(inner, pickFrame(listOf(first, inner), null) { it })
    }

    @Test
    fun twoColumnsReadLeftColumnFirstBetweenWideFrames() {
        val header = CropBox(0f, 0f, 1f, 0.1f)
        val left1 = CropBox(0f, 0.2f, 0.45f, 0.4f)
        val right1 = CropBox(0.55f, 0.15f, 1f, 0.4f)
        val left2 = CropBox(0f, 0.5f, 0.45f, 0.7f)
        val right2 = CropBox(0.55f, 0.5f, 1f, 0.7f)
        val footer = CropBox(0f, 0.8f, 1f, 0.9f)

        val order = readingOrder(listOf(footer, right2, left2, right1, left1, header)) { it }

        assertEquals(listOf(header, left1, left2, right1, right2, footer), order)
    }

    @Test
    fun jitteredSingleColumnReadsTopDown() {
        val first = CropBox(0.3f, 0.1f, 0.75f, 0.3f)
        val second = CropBox(0.25f, 0.5f, 0.7f, 0.7f)

        assertEquals(listOf(first, second), readingOrder(listOf(second, first)) { it })
    }

    @Test
    fun cornerIsFoundOutsideButSmallFrameCentreStillMoves() {
        val large = CropBox(100f, 100f, 300f, 300f)

        assertEquals(Corner.TOP_LEFT, cornerAt(90f, 90f, large, 24f))
        assertEquals(Corner.BOTTOM_RIGHT, cornerAt(295f, 290f, large, 24f))
        assertNull(cornerAt(200f, 200f, large, 24f))
        assertNull(cornerAt(115f, 115f, CropBox(100f, 100f, 130f, 130f), 24f))
    }

    private companion object {
        const val TOLERANCE = 0.001f
    }
}
