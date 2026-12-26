package com.yanlisdefteri.imaging

import com.yanlisdefteri.imaging.ops.toGray
import com.yanlisdefteri.imaging.text.glyphsOf
import org.junit.Assert.assertEquals
import org.junit.Test

private const val ROWS = 6
private const val WORDS = 6
private const val LETTERS = 5

/** Small, tightly set print runs into words under smoothing, which leaves no letters to find text lines by. */
class SmallPrintTest {
    @Test
    fun tightlySetLettersAreReadOneByOne() {
        checkNotNull(Engines.engine)
        val page =
            canvas {
                repeat(ROWS * WORDS * LETTERS) {
                    val letter = it % LETTERS
                    val x = LEFT + it / LETTERS % WORDS * 90 + letter * 11
                    val y = 100 + it / LETTERS / WORDS * 40
                    // an H shaped letter, two pixels from its neighbour
                    fillRect(x, y, 3, 16)
                    fillRect(x + 6, y, 3, 16)
                    fillRect(x + 3, y + 7, 3, 3)
                }
            }
        val gray = toGray(page)
        assertEquals(ROWS * WORDS * LETTERS, glyphsOf(gray).size)
        page.release()
        gray.release()
    }
}
