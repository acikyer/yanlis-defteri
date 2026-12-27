package com.yanlisdefteri.imaging

import com.yanlisdefteri.imaging.enhance.despeckle
import com.yanlisdefteri.imaging.ops.toGray
import com.yanlisdefteri.imaging.pipeline.tidyEdges
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc

private const val TEXT = 30.0

private fun white(): Mat {
    checkNotNull(Engines.engine)
    return Mat(400, 900, CvType.CV_8UC3, Scalar(255.0, 255.0, 255.0))
}

private fun Mat.block(
    x: Int,
    y: Int,
    width: Int,
    height: Int,
    level: Double = 0.0,
) = Imgproc.rectangle(this, Rect(x, y, width, height), Scalar(level, level, level), Imgproc.FILLED)

private fun Mat.darkPixels(rect: Rect): Int {
    val gray = toGray(submat(rect))
    val dark = Mat()
    Core.compare(gray, Scalar(214.0), dark, Core.CMP_LE)
    return Core.countNonZero(dark).also {
        gray.release()
        dark.release()
    }
}

class CleanupTest {
    @Test fun dashedLineAwayFromTextSurvivesDespecklingAndDustDoesNot() {
        val page = white()
        for (i in 0 until 12) page.block(60 + i * 30, 300 - i * 8, 16, 4)
        val dust = listOf(600 to 60, 660 to 130, 790 to 90, 850 to 330)
        for ((x, y) in dust) page.block(x, y, 4, 4)
        val pictures = Mat.zeros(page.size(), CvType.CV_8UC1)
        despeckle(page, pictures, TEXT)
        assertEquals(12 * 16 * 4, page.darkPixels(Rect(55, 200, 370, 110)))
        for ((x, y) in dust) assertEquals(0, page.darkPixels(Rect(x, y, 4, 4)))
        pictures.release()
        page.release()
    }

    @Test fun aShortRowOfSoftSpecksGoesButPrintedDotsStay() {
        val page = white()
        val source = white()
        for (i in 0 until 4) {
            page.block(600 + i * 22, 80, 4, 4)
            source.block(600 + i * 22, 80, 4, 4, 140.0)
            for (image in listOf(page, source)) image.block(600 + i * 14, 300, 4, 4)
        }
        val pictures = Mat.zeros(page.size(), CvType.CV_8UC1)
        despeckle(page, pictures, TEXT, source)
        assertEquals(0, page.darkPixels(Rect(590, 70, 100, 30)))
        assertEquals(4 * 4 * 4, page.darkPixels(Rect(590, 296, 100, 12)))
        listOf(pictures, page, source).forEach { it.release() }
    }

    @Test fun dustStrungAlongASideIsRemovedAndLettersStay() {
        val page = white()
        for (i in 0 until 20) page.block(40, 100 + i * 14, 4, 4)
        page.block(10, 20, 18, 30)
        page.block(300, 200, 60, 30)
        tidyEdges(page, page.clone(), TEXT)
        assertEquals(0, page.darkPixels(Rect(35, 95, 20, 290)))
        assertEquals(18 * 30, page.darkPixels(Rect(10, 20, 18, 30)))
        assertEquals(60 * 30, page.darkPixels(Rect(300, 200, 60, 30)))
        page.release()
    }

    @Test fun faintNumberAtTheEdgeComesOutWhole() {
        val source = white()
        // a pale stroke of which cleaning kept only the two darkest dots
        Imgproc.line(source, Point(20.0, 102.0), Point(20.0, 128.0), Scalar(170.0, 170.0, 170.0), 5)
        source.block(18, 100, 5, 6)
        source.block(18, 124, 5, 6)
        val cleaned = white()
        cleaned.block(18, 100, 5, 6)
        cleaned.block(18, 124, 5, 6)
        cleaned.block(200, 100, 300, 30)
        val before = cleaned.darkPixels(Rect(10, 95, 20, 40))
        tidyEdges(cleaned, source, TEXT)
        assertTrue(cleaned.darkPixels(Rect(10, 95, 20, 40)) > before * 2)
        assertEquals(300 * 30, cleaned.darkPixels(Rect(200, 100, 300, 30)))
        source.release()
        cleaned.release()
    }

    @Test fun shadowOfThePageEdgeIsNotBroughtBackAsANumber() {
        val source = white()
        source.block(0, 0, 24, 400, 90.0)
        val cleaned = white()
        cleaned.block(18, 100, 5, 6)
        cleaned.block(18, 124, 5, 6)
        cleaned.block(200, 100, 300, 30)
        tidyEdges(cleaned, source, TEXT)
        assertEquals(0, cleaned.darkPixels(Rect(0, 90, 60, 50)))
        assertEquals(300 * 30, cleaned.darkPixels(Rect(200, 100, 300, 30)))
        source.release()
        cleaned.release()
    }
}
