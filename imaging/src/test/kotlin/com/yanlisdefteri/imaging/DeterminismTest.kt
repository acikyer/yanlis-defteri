package com.yanlisdefteri.imaging

import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.imaging.ops.bytes
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

private fun fresh() = OpenCvImagingEngine { nu.pattern.OpenCV.loadLocally() }

class DeterminismTest {
    // first: building the pages below needs the native library the engine loads
    private val warm = fresh()
    private val shot = Shot(angle = 3.0, pitch = 7.0, curl = 60.0)
    private val photo = PhotoInput(shoot(bookPage(), shot), 26.0)
    private val box = photoBox(FIRST_QUESTION.area, shot, BOOK_WIDTH, BOOK_HEIGHT)

    private fun part(share: Double) = EditRecipe(crop = box.copy(bottom = box.top + (box.bottom - box.top) * share))

    @Test
    fun warmEngineGivesTheSamePixelsAsAColdOne() {
        // a larger box first: its page model covers the smaller one and must not leak into it
        warm.process(photo, EditRecipe(crop = NormRect(0.0, 0.0, 1.0, 1.0))).image.release()
        warm.process(photo, part(1.0)).image.release()
        for (share in listOf(0.6, 1.0, 0.6)) {
            val cold = fresh().process(photo, part(share)).image
            val again = warm.process(photo, part(share)).image
            assertEquals("rows at $share", cold.rows(), again.rows())
            assertEquals("cols at $share", cold.cols(), again.cols())
            assertArrayEquals("pixels at $share", cold.bytes(), again.bytes())
            cold.release()
            again.release()
        }
    }
}
