package com.yanlisdefteri.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class QuestionImageSampleTest {
    @Test
    fun sampleSizeKeepsWidthWithinLimit() {
        assertEquals(1, sampleSizeFor(1, 1600))
        assertEquals(1, sampleSizeFor(1600, 1600))
        assertEquals(2, sampleSizeFor(1601, 1600))
        assertEquals(4, sampleSizeFor(4000, 1600))
        assertEquals(8, sampleSizeFor(12000, 1600))
    }
}
