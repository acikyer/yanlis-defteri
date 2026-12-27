package com.yanlisdefteri.imaging

import com.yanlisdefteri.core.edit.QualityIssue
import com.yanlisdefteri.core.edit.QualityVerdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

class QualityTest {
    private val engine = Engines.engine

    private fun measure(image: Mat) = engine.measure(PhotoInput(image, 26.0))

    @Test
    fun sharpPhotoIsGood() {
        val quality = measure(shoot(textPage()))
        assertEquals(quality.toString(), QualityVerdict.GOOD, quality.verdict)
        assertTrue(quality.estimatedDpi >= 180)
    }

    @Test
    fun blurredPhotoMustBeRetaken() {
        val photo = shoot(textPage())
        val sharp = measure(photo).blurScore
        Imgproc.GaussianBlur(photo, photo, Size(0.0, 0.0), 4.0)
        val quality = measure(photo)
        assertTrue("sharp=$sharp blurred=${quality.blurScore}", quality.blurScore < sharp / 2)
        assertEquals(quality.toString(), QualityVerdict.RETAKE, quality.verdict)
        assertTrue(QualityIssue.BLURRY in quality.issues)
    }

    @Test
    fun darkPhotoIsReported() {
        val photo = shoot(textPage())
        Core.multiply(photo, Scalar(0.25, 0.25, 0.25), photo)
        val quality = measure(photo)
        assertTrue(quality.toString(), QualityIssue.DARK in quality.issues)
        assertEquals(QualityVerdict.RETAKE, quality.verdict)
    }

    @Test
    fun glareSpotIsLocated() {
        val photo = shoot(textPage())
        Imgproc.circle(photo, Point(450.0, 350.0), 110, Scalar(255.0, 255.0, 255.0), -1)
        val quality = measure(photo)
        assertTrue(quality.toString(), QualityIssue.GLARE in quality.issues)
        val box = requireNotNull(quality.glareBox)
        assertNotNull(box)
        assertTrue("$box", box.left < 0.25 && box.right > 0.25 && box.top < 0.25 && box.bottom > 0.25)
    }

    @Test
    fun brightPaperOnADarkTableIsNotGlare() {
        val photo =
            canvas(1800, 1400, java.awt.Color(40, 36, 34)) {
                color = java.awt.Color.WHITE
                fillRect(40, 640, 1720, 760)
                color = java.awt.Color.BLACK
                paragraph(SENTENCES, 720, 90)
            }
        val quality = measure(photo)
        assertTrue(quality.toString(), QualityIssue.GLARE !in quality.issues)
    }

    @Test
    fun printWashedOutByLightIsGlare() {
        val photo = shoot(textPage())
        val light = Mat.zeros(photo.size(), photo.type())
        Imgproc.ellipse(light, Point(0.0, 350.0), Size(650.0, 260.0), 0.0, 0.0, 360.0, Scalar(215.0, 215.0, 215.0), -1)
        Imgproc.GaussianBlur(light, light, Size(0.0, 0.0), 40.0)
        Core.add(photo, light, photo)
        val quality = measure(photo)
        assertTrue(quality.toString(), QualityIssue.GLARE in quality.issues)
    }

    @Test
    fun printErasedByASharpReflectionIsGlare() {
        val spots =
            listOf(
                Point(0.0, 700.0) to Size(800.0, 400.0),
                Point(900.0, 0.0) to Size(900.0, 500.0),
                Point(900.0, 700.0) to Size(600.0, 150.0),
                Point(1800.0, 700.0) to Size(900.0, 400.0),
                Point(0.0, 700.0) to Size(600.0, 150.0),
                Point(900.0, 650.0) to Size(1400.0, 300.0),
            )
        for ((centre, size) in spots) {
            val photo = shoot(textPage())
            val light = Mat.zeros(photo.size(), photo.type())
            Imgproc.ellipse(light, centre, size, 20.0, 0.0, 360.0, Scalar(255.0, 255.0, 255.0), -1)
            Imgproc.GaussianBlur(light, light, Size(0.0, 0.0), 3.0)
            Core.add(photo, light, photo)
            val quality = measure(photo)
            assertTrue("$centre $quality", QualityIssue.GLARE in quality.issues)
        }
    }

    @Test
    fun anEmptyWhiteBoxOnATintedPageIsNotGlare() {
        for ((width, height) in listOf(1000 to 400, 700 to 200, 400 to 200)) {
            val photo =
                canvas(1800, 1400, java.awt.Color(205, 205, 205)) {
                    color = java.awt.Color.BLACK
                    paragraph(SENTENCES.take(4), 110)
                    paragraph(SENTENCES.take(4), 900)
                    color = java.awt.Color.WHITE
                    rotate(Math.toRadians(2.0), 900.0, 600.0)
                    fillRoundRect(300, 420, width, height, 30, 30)
                }
            val quality = measure(photo)
            assertTrue("$width $quality", QualityIssue.GLARE !in quality.issues)
        }
    }

    @Test
    fun aFinerPhotoIsJudgedLikeACoarseOne() {
        val photo = shoot(textPage())
        val fine = Mat()
        Imgproc.resize(photo, fine, Size(), 2.2, 2.2, Imgproc.INTER_CUBIC)
        Imgproc.GaussianBlur(fine, fine, Size(0.0, 0.0), 6.6)
        val quality = measure(fine)
        assertEquals(quality.toString(), QualityVerdict.SOFT, quality.verdict)
        photo.release()
    }

    @Test
    fun readablePageWithColouredLinesIsNotGlare() {
        for (ink in listOf(java.awt.Color(255, 140, 40), java.awt.Color(150, 150, 150))) {
            val photo =
                canvas(2000, 1600, java.awt.Color(45, 55, 70)) {
                    color = java.awt.Color.WHITE
                    fillRect(150, 740, 1700, 860)
                    color = ink
                    paragraph(SENTENCES.take(3), 810)
                    color = java.awt.Color.BLACK
                    paragraph(SENTENCES + SENTENCES.take(3), 996)
                }
            val quality = measure(photo)
            assertTrue("$ink $quality", QualityIssue.GLARE !in quality.issues)
        }
    }

    @Test
    fun slightlyBlurredButReadablePhotoIsNotRejected() {
        val photo = shoot(textPage())
        Imgproc.GaussianBlur(photo, photo, Size(0.0, 0.0), 3.0)
        val quality = measure(photo)
        assertTrue(quality.toString(), QualityIssue.BLURRY in quality.issues)
        assertEquals(quality.toString(), QualityVerdict.SOFT, quality.verdict)
    }

    @Test
    fun straightBordersDoNotMakeSharpPrintLookBlurred() {
        val photo =
            canvas(2400, 2800) {
                textFont(40)
                repeat(5) { drawString(SENTENCES[it], 320, 450 + it * 85) }
                color = java.awt.Color(30, 30, 30)
                fillRect(0, 1100, 2400, 550)
                fillRect(0, 2200, 2400, 600)
            }
        val quality = measure(photo)
        assertTrue(quality.toString(), QualityIssue.BLURRY !in quality.issues)
    }

    @Test
    fun tinyPrintIsLowResolution() {
        val photo = shoot(textPage())
        val small =
            com.yanlisdefteri.imaging.ops
                .resized(photo, 0.4)
        val quality = measure(small)
        assertTrue(quality.toString(), QualityIssue.LOW_RESOLUTION in quality.issues)
    }

    private fun shortQuestion(
        lines: Int,
        size: Int = 34,
        ink: java.awt.Color = java.awt.Color.BLACK,
        paper: java.awt.Color = java.awt.Color.WHITE,
    ): Mat =
        canvas(1200, 1600, paper) {
            color = ink
            textFont(size)
            repeat(lines) { drawString(SENTENCES[it % SENTENCES.size].take(2200 / size), 60, 80 + it * size * 3 / 2) }
        }

    @Test
    fun sharpShortQuestionIsNotBlurred() {
        val pages =
            listOf(
                shortQuestion(6),
                shortQuestion(1),
                shortQuestion(4, ink = java.awt.Color(150, 150, 150)),
                shortQuestion(4, paper = java.awt.Color(250, 220, 120)),
            )
        for (page in pages) {
            val quality = measure(page)
            assertEquals(quality.toString(), QualityVerdict.GOOD, quality.verdict)
        }
    }

    @Test
    fun heavilyResampledPhotoIsNotGood() {
        val page = shortQuestion(20, 48)
        val small = Mat()
        Imgproc.resize(page, small, Size(150.0, 200.0), 0.0, 0.0, Imgproc.INTER_AREA)
        Imgproc.resize(small, page, Size(1200.0, 1600.0), 0.0, 0.0, Imgproc.INTER_CUBIC)
        val quality = measure(page)
        assertTrue(quality.toString(), quality.verdict != QualityVerdict.GOOD && QualityIssue.BLURRY in quality.issues)
    }

    @Test
    fun slightlyBlurredShortQuestionIsSoft() {
        val page = shortQuestion(3)
        Imgproc.GaussianBlur(page, page, Size(0.0, 0.0), 2.5)
        val quality = measure(page)
        assertTrue(quality.toString(), QualityIssue.BLURRY in quality.issues)
        assertEquals(quality.toString(), QualityVerdict.SOFT, quality.verdict)
    }

    @Test
    fun pageWithoutPrintIsNotCalledBlurred() {
        val quality = measure(canvas { })
        assertEquals(quality.toString(), setOf(QualityIssue.NO_TEXT), quality.issues)
    }

    @Test
    fun emptyAndTooSmallInputsAskForARetake() {
        val blank = measure(canvas { })
        val tiny = measure(Mat(20, 20, org.opencv.core.CvType.CV_8UC3, Scalar(0.0, 0.0, 0.0)))
        assertTrue(QualityIssue.NO_TEXT in blank.issues)
        assertEquals(setOf(QualityIssue.TOO_SMALL), tiny.issues)
        assertEquals(QualityVerdict.RETAKE, tiny.verdict)
    }
}
