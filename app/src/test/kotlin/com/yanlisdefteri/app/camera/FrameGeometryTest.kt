package com.yanlisdefteri.app.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FrameGeometryTest {
    @Test
    fun tallViewCropsTheSidesEvenly() {
        // 480x640 kare 400x800 görünümde 1,25 katına çıkar; her yandan 100 px taşar.
        val center = mapToView(FramePoint(240f, 320f), 480, 640, 400f, 800f)
        val corner = mapToView(FramePoint(0f, 0f), 480, 640, 400f, 800f)

        assertEquals(FramePoint(200f, 400f), center)
        assertEquals(FramePoint(-100f, 0f), corner)
    }

    @Test
    fun wideViewCropsTopAndBottom() {
        val corner = mapToView(FramePoint(480f, 640f), 480, 640, 960f, 640f)

        assertEquals(FramePoint(960f, 960f), corner)
    }

    @Test
    fun orientationMapsToSurfaceRotation() {
        assertEquals(0, surfaceRotationFor(0))
        assertEquals(0, surfaceRotationFor(44))
        assertEquals(3, surfaceRotationFor(45))
        assertEquals(2, surfaceRotationFor(180))
        assertEquals(1, surfaceRotationFor(270))
        assertEquals(0, surfaceRotationFor(315))
        assertNull(surfaceRotationFor(-1))
    }

    @Test
    fun hintChangesOnlyAfterStayingStable() {
        val stabilizer = HintStabilizer()

        assertNull(stabilizer.update(FrameHint.DARK, 0))
        assertEquals(FrameHint.DARK, stabilizer.update(FrameHint.DARK, 500))
        assertEquals(FrameHint.DARK, stabilizer.update(FrameHint.READY, 600))
        assertEquals(FrameHint.DARK, stabilizer.update(FrameHint.DARK, 900))
        assertEquals(FrameHint.DARK, stabilizer.update(FrameHint.READY, 1000))
        assertEquals(FrameHint.DARK, stabilizer.update(FrameHint.READY, 1499))
        assertEquals(FrameHint.READY, stabilizer.update(FrameHint.READY, 1500))
    }
}
