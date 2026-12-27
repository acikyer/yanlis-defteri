package com.yanlisdefteri.app.ui.edit

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private val LIMITS = TouchLimits(reach = 24f, minTarget = 48f, width = 400f, height = 300f)

class CropGrabTest {
    private val small = CropBox(100f, 100f, 132f, 117f)

    @Test
    fun smallFrameTargetGrowsAroundItsCentre() {
        assertEquals(CropBox(92f, 84.5f, 140f, 132.5f), small.reachable(48f, 400f, 300f))
    }

    @Test
    fun targetStaysInsideTheCanvas() {
        assertEquals(CropBox(0f, 252f, 48f, 300f), CropBox(2f, 280f, 12f, 298f).reachable(48f, 400f, 300f))
    }

    @Test
    fun largeFrameTargetIsTheFrameItself() {
        val large = CropBox(10f, 10f, 200f, 100f)

        assertEquals(large, large.reachable(48f, 400f, 300f))
    }

    @Test
    fun touchBesideASmallFrameMovesIt() {
        val frames = listOf(1 to small)

        assertEquals(Grab(1, null), grabAt(Offset(116f, 96f), frames, 1, LIMITS))
        assertEquals(Grab(1, null), grabAt(Offset(116f, 108f), frames, 1, LIMITS))
        assertNull(grabAt(Offset(116f, 60f), frames, 1, LIMITS))
    }

    @Test
    fun touchAtACornerOfASmallSelectedFrameResizesIt() {
        assertEquals(Grab(1, Corner.TOP_LEFT), grabAt(Offset(98f, 98f), listOf(1 to small), 1, LIMITS))
    }

    @Test
    fun betweenTwoSmallNeighboursTheNearerOneWins() {
        val frames = listOf(1 to small, 2 to CropBox(100f, 130f, 132f, 147f))

        assertEquals(Grab(1, null), grabAt(Offset(116f, 121f), frames, 0, LIMITS))
        assertEquals(Grab(2, null), grabAt(Offset(116f, 126f), frames, 0, LIMITS))
    }

    @Test
    fun frameHoldingTheTouchBeatsANeighboursGrownTarget() {
        val frames = listOf(1 to small, 2 to CropBox(100f, 120f, 300f, 220f))

        assertEquals(Grab(2, null), grabAt(Offset(116f, 122f), frames, 0, LIMITS))
    }
}
