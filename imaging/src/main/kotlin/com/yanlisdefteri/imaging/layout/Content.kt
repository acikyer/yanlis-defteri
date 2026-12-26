// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.layout

import com.yanlisdefteri.imaging.ops.median
import com.yanlisdefteri.imaging.ops.withMats
import com.yanlisdefteri.imaging.text.Blob
import com.yanlisdefteri.imaging.text.LineLinker
import com.yanlisdefteri.imaging.text.blobs
import com.yanlisdefteri.imaging.text.glyphs
import com.yanlisdefteri.imaging.text.inkMask
import org.opencv.core.Mat

/** Every mark of an upright page: [marks] are all ink blobs, [lines] the text lines among the glyphs. */
class Content(
    val marks: List<Blob>,
    val lines: List<List<Blob>>,
    val textHeight: Double,
)

fun contentOf(gray: Mat): Content =
    withMats { m ->
        val mask = m.track(inkMask(gray))
        val all = blobs(mask).filter { it.area > 6 && it.w < 0.6 * gray.cols() && it.h < 0.4 * gray.rows() }
        val letters = glyphs(all)
        val chains = LineLinker(letters).link(minLength = 3).map { line -> line.map { letters[it] } }
        val heights = chains.flatten().map { it.h.toDouble() }.ifEmpty { letters.map { it.h.toDouble() } }
        Content(all, chains, if (heights.isEmpty()) 20.0 else median(heights.toDoubleArray()))
    }
