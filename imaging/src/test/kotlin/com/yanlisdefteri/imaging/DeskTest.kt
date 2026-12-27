package com.yanlisdefteri.imaging

import com.yanlisdefteri.imaging.ops.toGray
import com.yanlisdefteri.imaging.pipeline.tidyEdges
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.Rect
import org.opencv.core.Scalar
import java.awt.Color
import java.awt.Graphics2D
import java.util.Random

private const val SIZE = 30.0
private const val EDGE = 90

private fun tidied(
    rect: Rect,
    draw: Graphics2D.() -> Unit,
): Double {
    val page =
        canvas {
            textFont(30)
            SENTENCES.take(4).forEachIndexed { i, line -> drawString(line, 200, 300 + i * 50) }
            draw()
        }
    val cleaned = page.clone()
    tidyEdges(cleaned, page, SIZE)
    val share = darkShare(cleaned, rect)
    page.release()
    cleaned.release()
    return share
}

private fun darkShare(
    image: Mat,
    rect: Rect,
): Double {
    val gray = toGray(image.submat(rect))
    val dark = Mat()
    Core.compare(gray, Scalar(214.0), dark, Core.CMP_LE)
    return Core.countNonZero(dark).toDouble().div(rect.area()).also {
        gray.release()
        dark.release()
    }
}

/** A table top down the left side, with grain of the given spread and pale flecks. */
private fun Graphics2D.table(spread: Int) {
    val random = Random(7)
    for (x in 0 until EDGE step 3) {
        for (y in 0 until PAGE_HEIGHT step 3) {
            val level = 25 + random.nextInt(spread)
            color = Color(level, level, level)
            fillRect(x, y, 3, 3)
        }
    }
    color = Color(170, 170, 170)
    repeat(120) { fillOval(random.nextInt(EDGE - 8), random.nextInt(PAGE_HEIGHT - 8), 3 + random.nextInt(6), 4) }
}

class DeskTest {
    @Before
    fun load() {
        checkNotNull(Engines.engine)
    }

    @Test
    fun aDarkTitleStripWithPaleWritingIsKept() {
        val share =
            tidied(Rect(0, 0, PAGE_WIDTH, 80)) {
                color = Color(30, 30, 30)
                fillRect(0, 0, PAGE_WIDTH, 80)
                color = Color.WHITE
                textFont(34)
                drawString("DOĞRUSAL DENKLEMLER TESTİ", 420, 52)
            }
        assertTrue("share=$share", share > 0.85)
    }

    @Test
    fun aPlainDarkTableIsCleared() {
        val share =
            tidied(Rect(0, 0, EDGE, PAGE_HEIGHT)) {
                color = Color(25, 25, 25)
                fillRect(0, 0, EDGE, PAGE_HEIGHT)
            }
        assertEquals(0.0, share, 0.0)
    }

    @Test
    fun aGrainyTableIsCleared() {
        val share = tidied(Rect(0, 0, EDGE, PAGE_HEIGHT)) { table(30) }
        assertTrue("share=$share", share < 0.01)
    }

    @Test
    fun aSpeckledTableWithAFewGlintsInARowIsCleared() {
        val share =
            tidied(Rect(0, 0, EDGE, PAGE_HEIGHT)) {
                table(30)
                for (i in 0..3) fillRect(10 + i * 19, 500, 12, 20)
            }
        assertTrue("share=$share", share < 0.05)
    }
}
