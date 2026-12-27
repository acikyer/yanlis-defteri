// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.pipeline

import com.yanlisdefteri.imaging.ops.withMats
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Rect
import org.opencv.imgproc.Imgproc
import kotlin.math.abs

private const val WRITING = 4
private const val SPECKS = 3
private const val BLANK = 3

// a title strip has letter sized holes set side by side on one line; the grain of a table does not
internal fun writtenOn(
    labels: IntArray,
    part: Int,
    box: Rect,
    cols: Int,
    textHeight: Double,
): Boolean {
    val holes = holesOf(labels, part, box, cols)
    val letters =
        holes.filter {
            val enclosed = it.x > 0 && it.y > 0 && it.x + it.width < box.width && it.y + it.height < box.height
            enclosed && it.height > 0.4 * textHeight && it.height < 2.5 * textHeight && it.width < 3 * textHeight
        }
    // grain and glints come with far more specks than the dots and accents of real writing
    return holes.size <= SPECKS * letters.size && letters.any { inLine(it, letters, textHeight) }
}

// a frame or a table closes large blanks in; nothing closes the page in from the side of the table
internal fun framing(
    labels: IntArray,
    part: Int,
    box: Rect,
    cols: Int,
    textHeight: Double,
): Boolean =
    holesOf(labels, part, box, cols).any {
        val enclosed = it.x > 0 && it.y > 0 && it.x + it.width < box.width && it.y + it.height < box.height
        enclosed && minOf(it.width, it.height) > BLANK * textHeight
    }

/** Boxes of whatever in [box] is not the component itself. */
private fun holesOf(
    labels: IntArray,
    part: Int,
    box: Rect,
    cols: Int,
): List<Rect> =
    withMats { m ->
        val rest = m.track(Mat(box.height, box.width, CvType.CV_8U))
        val pixels =
            ByteArray(box.width * box.height) {
                val at = (box.y + it / box.width) * cols + box.x + it % box.width
                if (labels[at] == part) 0 else -1
            }
        rest.put(0, 0, pixels)
        val stats = m.mat()
        val count = Imgproc.connectedComponentsWithStats(rest, m.mat(), stats, m.mat(), 4)
        val table = IntArray(count * 5)
        stats.get(0, 0, table)
        (1 until count).map { Rect(table[it * 5], table[it * 5 + 1], table[it * 5 + 2], table[it * 5 + 3]) }
    }

/** True when [first] starts a run of letters on one baseline with no wide blank between them. */
private fun inLine(
    first: Rect,
    letters: List<Rect>,
    textHeight: Double,
): Boolean {
    val level =
        letters.filter {
            val sameFoot = abs(it.y + it.height - first.y - first.height) < 0.25 * textHeight
            it.x >= first.x && sameFoot && abs(it.height - first.height) < 0.5 * textHeight
        }
    var end = first.x
    var count = 0
    for (letter in level.sortedBy { it.x }) {
        if (letter.x - end > 1.5 * textHeight) break
        end = letter.x + letter.width
        count++
    }
    return count >= WRITING
}
