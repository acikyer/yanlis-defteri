package com.yanlisdefteri.app.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameAnalyzerTest {
    private val analyzer = FrameAnalyzer()

    private fun page() = SyntheticFrame().text(lines = 8, top = 220)

    @Test
    fun straightLinedPageIsReadyWithCornersAroundTheText() {
        val report = analyzer.analyze(page())

        assertEquals(FrameHint.READY, report.hint)
        assertEquals(480, report.width)
        assertEquals(640, report.height)
        val (topLeft, topRight, bottomRight) = report.corners
        val bottomLeft = report.corners.last()
        assertEquals(74f, topLeft.x, 6f)
        assertEquals(214f, topLeft.y, 6f)
        assertEquals(402f, topRight.x, 10f)
        assertEquals(403f, bottomRight.y, 6f)
        assertEquals(topLeft.x, bottomLeft.x, 1f)
    }

    @Test
    fun tiltedPageAsksToHoldThePhoneStraightAndRotatesTheQuad() {
        val report = analyzer.analyze(SyntheticFrame().text(lines = 8, top = 220, degrees = 14))

        assertEquals(FrameHint.TILTED, report.hint)
        val (topLeft, topRight) = report.corners
        val degrees = Math.toDegrees(kotlin.math.atan2((topRight.y - topLeft.y).toDouble(), (topRight.x - topLeft.x).toDouble()))
        assertEquals(14.0, degrees, 2.0)
    }

    @Test
    fun smallTiltIsAccepted() {
        assertEquals(FrameHint.READY, analyzer.analyze(SyntheticFrame().text(lines = 8, top = 220, degrees = -5)).hint)
    }

    @Test
    fun darkFrameWinsOverEverythingElse() {
        val report = analyzer.analyze(SyntheticFrame(paper = 40).text(lines = 8, top = 220, ink = 5))

        assertEquals(FrameHint.DARK, report.hint)
        assertTrue(report.corners.isEmpty())
    }

    @Test
    fun saturatedPatchOverTheTextIsGlare() {
        val frame = page().fill(180, 250, 300, 340, 255)

        assertEquals(FrameHint.GLARE, analyzer.analyze(frame).hint)
    }

    @Test
    fun uniformlyWhitePaperIsNotGlare() {
        val frame = SyntheticFrame(paper = 255).text(lines = 8, top = 220)

        assertEquals(FrameHint.READY, analyzer.analyze(frame).hint)
    }

    @Test
    fun brightSpotAwayFromTheTextIsNotGlare() {
        assertEquals(FrameHint.READY, analyzer.analyze(page().fill(20, 560, 120, 630, 255)).hint)
    }

    @Test
    fun emptyPageHasNoText() {
        val report = analyzer.analyze(SyntheticFrame())

        assertEquals(FrameHint.NO_TEXT, report.hint)
        assertTrue(report.corners.isEmpty())
    }

    @Test
    fun tinyTextAsksToComeCloser() {
        val frame = SyntheticFrame().text(lines = 20, top = 250, pitch = 5, glyph = 3)

        assertEquals(FrameHint.SMALL_TEXT, analyzer.analyze(frame).hint)
    }

    @Test
    fun smallTextWarningDoesNotFlickerAroundTheLimit() {
        val frame = SyntheticFrame().text(lines = 8, top = 220, pitch = 20, glyph = 9)
        // Satır aralığı 20 piksel: 1200'de 37,5 px (sınırda), 1600'de 50 px.
        assertEquals(FrameHint.READY, analyzer.analyze(frame, captureLongSide = 1200).hint)
        assertEquals(FrameHint.SMALL_TEXT, analyzer.analyze(frame, captureLongSide = 1000).hint)
        assertEquals(FrameHint.SMALL_TEXT, analyzer.analyze(frame, captureLongSide = 1200).hint)
        assertEquals(FrameHint.READY, analyzer.analyze(frame, captureLongSide = 1600).hint)
    }

    @Test
    fun blockNearestToTheCenterIsChosenAmongTwo() {
        val frame = SyntheticFrame().text(lines = 3, top = 40).text(lines = 5, top = 270)
        val report = analyzer.analyze(frame)

        assertEquals(264f, report.corners[0].y, 8f)
        assertEquals(382f, report.corners[2].y, 8f)
    }

    @Test
    fun sidewaysSensorBufferIsReadUpright() {
        val upright = page()
        // Sensör tamponu 640x480'dir; 90 derece çevrilince dik kareyi vermelidir.
        val sensor = ByteArray(640 * 480)
        for (y in 0 until 640) {
            for (x in 0 until 480) sensor[(479 - x) * 640 + y] = upright.pixels[y * 480 + x]
        }

        val report = analyzer.analyze(LumaPlane(sensor, 640, 480, 640, 90), 4000)

        assertEquals(analyzer.analyze(upright), report)
    }

    @Test
    fun everyRotationAndRowPaddingIsUndone() {
        // 3x2 kaynak, satır sonunda bir dolgu baytı.
        val source = byteArrayOf(1, 2, 3, 0, 4, 5, 6, 0)
        val image = LumaImage()
        val expected =
            mapOf(
                0 to listOf(1, 2, 3, 4, 5, 6),
                90 to listOf(4, 1, 5, 2, 6, 3),
                180 to listOf(6, 5, 4, 3, 2, 1),
                270 to listOf(3, 6, 2, 5, 1, 4),
            )

        expected.forEach { (degrees, pixels) ->
            image.load(LumaPlane(source, 3, 2, 4, degrees))
            assertEquals("$degrees", pixels, image.pixels.map { it.toInt() })
        }
    }
}
