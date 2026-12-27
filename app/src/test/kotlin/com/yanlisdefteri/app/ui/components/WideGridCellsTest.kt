package com.yanlisdefteri.app.ui.components

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class WideGridCellsTest {
    private fun count(width: Int): Int =
        with(WideGridCells(columns = 3, wideCell = 130.dp)) {
            Density(1f).calculateCrossAxisCellSizes(width, 9).size
        }

    @Test
    fun portraitWidthsKeepTheColumnCount() {
        assertEquals(listOf(3, 3, 3), listOf(284, 354, 444).map(::count))
    }

    @Test
    fun wideWidthsAddColumns() {
        assertEquals(listOf(5, 7), listOf(604, 855).map(::count))
    }
}
