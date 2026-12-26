package com.yanlisdefteri.app.ui.topics

import org.junit.Assert.assertEquals
import org.junit.Test

class ColumnFitTest {
    // 320 piksel, 10 boşluk, 10 iç boşluk: hücre içi 3 sütunda 80, 2 sütunda 135.
    private fun columns(widestWord: Int) = columnsThatFit(widestWord, available = 320, gap = 10, padding = 10)

    @Test
    fun picksTheMostColumnsWhereTheWidestWordFits() {
        assertEquals(3, columns(0))
        assertEquals(3, columns(80))
        assertEquals(2, columns(81))
        assertEquals(2, columns(135))
        assertEquals(1, columns(136))
    }

    @Test
    fun staysAtOneColumnWhenNothingFits() {
        assertEquals(1, columns(1_000))
        assertEquals(1, columnsThatFit(10, available = 0, gap = 10, padding = 10))
    }
}
