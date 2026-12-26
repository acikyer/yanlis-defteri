package com.yanlisdefteri.app.ui.scan

import android.util.Size
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AnalysisResolutionTest {
    private val small = Size(1280, 960)
    private val wide = Size(1920, 1080)
    private val minimum = Size(1920, 1440)
    private val target = Size(2560, 1920)
    private val huge = Size(4000, 3000)

    private fun first(vararg sizes: Size) = preferredAnalysisSizes(sizes.toList()).first()

    @Test
    fun picksTheTargetThenTheClosestSufficientSize() {
        assertEquals(target, first(small, minimum, huge, target))
        assertEquals(minimum, first(small, huge, minimum, wide))
        assertEquals(huge, first(small, wide, huge))
        assertEquals(wide, first(small, wide))
    }

    @Test
    fun selectorAsksForTheLargeFrame() {
        assertEquals(target, analysisResolution().resolutionStrategy?.boundSize)
    }

    @Test
    fun zoomStaysWithinWhatTheCameraSupports() {
        assertEquals(1.5f, defaultZoom(8f))
        assertEquals(1.2f, defaultZoom(1.2f))
        assertEquals(1f, defaultZoom(1f))
    }
}
