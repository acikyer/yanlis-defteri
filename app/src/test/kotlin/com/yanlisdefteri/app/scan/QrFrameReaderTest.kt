package com.yanlisdefteri.app.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QrFrameReaderTest {
    private val reader = QrFrameReader()

    @Test
    fun readsSmallCodeAndItsOuterCorners() {
        val code = PlacedCode("YD1:42", 640f, 480f, side = 84f)

        val found = reader.read(frameOf(code)).single()

        assertEquals("YD1:42", found.content)
        assertCorners(code, found, tolerance = 5f)
    }

    @Test
    fun readsRotatedCodes() {
        for (degrees in listOf(7f, 30f, 45f, 90f, 135f, 180f, 250f)) {
            val code = PlacedCode("YD1:42", 600f, 450f, side = 126f, degrees = degrees)

            val found = reader.read(frameOf(code))

            assertEquals("$degrees derece", listOf("YD1:42"), found.map { it.content })
            assertCorners(code, found.single(), tolerance = 9f)
        }
    }

    @Test
    fun readsTiltedAndNoisyCode() {
        val code = PlacedCode("YD1:123456", 700f, 500f, side = 147f, degrees = 12f, tilt = 0.7f)

        val found = reader.read(frameOf(code, noise = 35)).single()

        assertEquals("YD1:123456", found.content)
        assertCorners(code, found, tolerance = 14f)
    }

    @Test
    fun putsCodeNearestCentreFirst() {
        val far = PlacedCode("YD1:1", 200f, 200f, side = 105f)
        val near = PlacedCode("YD1:2", 700f, 520f, side = 105f)

        assertEquals(listOf("YD1:2", "YD1:1"), reader.read(frameOf(far, near)).map { it.content })
        assertEquals(listOf("YD1:2", "YD1:1"), QrFrameReader().read(frameOf(near, far)).map { it.content })
    }

    @Test
    fun findsNothingOnBlankPaper() {
        assertEquals(emptyList<DetectedCode>(), reader.read(frameOf(noise = 20)))
    }

    @Test
    fun returnsForeignContentUnchanged() {
        val code = PlacedCode("https://example.org/a", 640f, 480f, side = 165f)

        assertEquals("https://example.org/a", reader.read(frameOf(code)).single().content)
    }

    @Test
    fun honoursRowStridePadding() {
        val code = PlacedCode("YD1:9", 320f, 240f, side = 105f)

        val found = reader.read(frameOf(code, width = 640, height = 480, rowStride = 704)).single()

        assertEquals("YD1:9", found.content)
        assertCorners(code, found, tolerance = 5f, width = 640, height = 480)
    }

    @Test
    fun turnsCornersUprightByRotation() {
        val code = PlacedCode("YD1:5", 160f, 120f, side = 105f)
        val expected = mapOf(0 to (0.25f to 0.25f), 90 to (0.75f to 0.25f), 180 to (0.75f to 0.75f), 270 to (0.25f to 0.75f))

        for ((rotation, centre) in expected) {
            val found = reader.read(frameOf(code, width = 640, height = 480, rotationDegrees = rotation)).single()

            assertEquals(
                "$rotation yatay",
                centre.first,
                found.corners
                    .map { it.x }
                    .average()
                    .toFloat(),
                0.01f,
            )
            assertEquals(
                "$rotation dikey",
                centre.second,
                found.corners
                    .map { it.y }
                    .average()
                    .toFloat(),
                0.01f,
            )
        }
    }

    @Test
    fun readsOnlyCroppedRegionAndMeasuresWithinIt() {
        val hidden = PlacedCode("YD1:1", 100f, 480f, side = 105f)
        val visible = PlacedCode("YD1:2", 640f, 480f, side = 105f)

        val found = reader.read(frameOf(hidden, visible, crop = FrameCrop(320, 0, 640, 960))).single()

        assertEquals("YD1:2", found.content)
        assertEquals(
            0.5f,
            found.corners
                .map { it.x }
                .average()
                .toFloat(),
            0.01f,
        )
        assertEquals(
            0.5f,
            found.corners
                .map { it.y }
                .average()
                .toFloat(),
            0.01f,
        )
    }

    private fun assertCorners(
        code: PlacedCode,
        found: DetectedCode,
        tolerance: Float,
        width: Int = 1280,
        height: Int = 960,
    ) {
        val actual = found.corners.map { it.x * width to it.y * height }
        for ((x, y) in code.corners()) {
            assertTrue(
                "köşe ($x, $y) bulunanlar $actual",
                actual.any { kotlin.math.hypot(it.first - x, it.second - y) <= tolerance },
            )
        }
    }
}
