package com.yanlisdefteri.app.paper

import com.yanlisdefteri.app.paper.draw.cutLines
import com.yanlisdefteri.core.sheet.RectMm
import org.junit.Assert.assertEquals
import org.junit.Test

class CutLinesTest {
    @Test
    fun sharedBordersAreDrawnOnce() {
        val cards =
            listOf(
                RectMm(10.0, 20.0, 90.0, 50.0),
                RectMm(100.0, 20.0, 90.0, 50.0),
                RectMm(10.0, 20.0 + 50.0, 180.0, 40.0),
            )

        val lines = cutLines(cards).map { listOf(it.x, it.y, it.width, it.height) }

        assertEquals(
            listOf(
                listOf(10.0, 20.0, 180.0, 0.0),
                listOf(10.0, 70.0, 180.0, 0.0),
                listOf(10.0, 110.0, 180.0, 0.0),
                listOf(10.0, 20.0, 0.0, 90.0),
                listOf(100.0, 20.0, 0.0, 50.0),
                listOf(190.0, 20.0, 0.0, 90.0),
            ),
            lines.sortedWith(compareByDescending<List<Double>> { it[2] > 0 }.thenBy { it[if (it[2] > 0) 1 else 0] }),
        )
    }
}
