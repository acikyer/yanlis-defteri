package com.yanlisdefteri.app.camera

import org.junit.Assert.assertEquals
import org.junit.Test

class InkPointsTest {
    private fun InkPoints.found(frame: SyntheticFrame): List<Pair<Int, Int>> {
        val image = LumaImage().apply { load(LumaPlane(frame.pixels, frame.width, frame.height, frame.width, 0)) }
        extract(image)
        return List(size) { xs[it] to ys[it] }
    }

    @Test
    fun aShapeChangeWithTheSameAreaLeavesNothingBehind() {
        val portrait = SyntheticFrame().text(lines = 8, top = 220)
        val landscape = SyntheticFrame(width = 640, height = 480).text(lines = 8, top = 4, left = 4, right = 600)
        val reused = InkPoints()

        reused.found(portrait)

        assertEquals(InkPoints().found(landscape), reused.found(landscape))
        assertEquals(InkPoints().found(portrait), reused.found(portrait))
    }
}
