package com.yanlisdefteri.imaging

import com.yanlisdefteri.core.edit.EditRecipe
import org.junit.Assert.assertTrue
import org.junit.Test
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

class DistantPageTest {
    @Test
    fun curledPageWithSmallPrintIsStillFlattened() {
        val engine = Engines.engine
        val near = shoot(textPage())
        // the same page from about three times as far: letters well under the text finder's smallest size
        val far = Mat()
        Imgproc.resize(near, far, Size(), 0.35, 0.35, Imgproc.INTER_AREA)
        val result = engine.process(PhotoInput(far, 26.0), EditRecipe())
        assertTrue(result.flattened)
        assertTrue("tilt=${result.residualTiltDeg}", result.residualTiltDeg <= 0.7)
        listOf(near, far).forEach { it.release() }
    }
}
