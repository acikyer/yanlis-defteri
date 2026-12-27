package com.yanlisdefteri.imaging

import com.yanlisdefteri.imaging.enhance.balanced
import com.yanlisdefteri.imaging.ops.bytes
import org.junit.Assert.assertTrue
import org.junit.Test
import org.opencv.core.Mat
import java.awt.Color

private fun bgrAt(
    image: Mat,
    x: Int,
    y: Int,
): List<Int> {
    val pixel = image.submat(y, y + 1, x, x + 1).clone()
    return pixel.bytes().map { it.toInt() and 0xff }
}

class PaperCastTest {
    @Test
    fun aColouredBoxOnTheLitSideIsNotTakenForPaper() {
        checkNotNull(Engines.engine)
        val page =
            canvas(400, 400, Color(190, 190, 190)) {
                color = Color(240, 225, 130)
                fillRect(20, 20, 360, 180)
            }
        val out = balanced(page)
        assertTrue("paper=${bgrAt(out, 200, 300)}", bgrAt(out, 200, 300) == listOf(190, 190, 190))
        assertTrue("box=${bgrAt(out, 200, 100)}", bgrAt(out, 200, 100) == listOf(130, 225, 240))
    }
}
