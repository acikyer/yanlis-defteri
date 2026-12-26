package com.yanlisdefteri.app.pdf

import org.junit.Assert.assertEquals
import org.junit.Test

class PrintSizeTest {
    @Test
    fun a4IsRenderedAt300Dpi() {
        assertEquals(PixelSize(2480, 3508), printSize(595, 842))
        assertEquals(PixelSize(2480, 3508), printSize(595, 841))
        assertEquals(PixelSize(3508, 2480), printSize(842, 595))
    }

    @Test
    fun smallerPagesScaleBy300Over72() {
        assertEquals(PixelSize(1500, 750), printSize(360, 180))
    }

    @Test
    fun largePagesAreLimitedTo4096OnTheLongSide() {
        assertEquals(PixelSize(2896, 4096), printSize(1684, 2382))
        assertEquals(PixelSize(4096, 410), printSize(10000, 1000))
    }

    @Test
    fun degeneratePageStillHasAPixel() {
        assertEquals(PixelSize(1, 1), printSize(0, 0))
    }
}
