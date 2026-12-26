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
    fun tinyPrintIsLowResolution() {
        val photo = shoot(textPage())
        val small =
            com.yanlisdefteri.imaging.ops
                .resized(photo, 0.4)
        val quality = measure(small)
        assertTrue(quality.toString(), QualityIssue.LOW_RESOLUTION in quality.issues)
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
