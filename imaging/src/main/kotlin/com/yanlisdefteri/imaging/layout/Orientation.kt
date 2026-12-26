// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.layout

import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.resized
import com.yanlisdefteri.imaging.ops.rotateQuarter
import com.yanlisdefteri.imaging.ops.toGray
import com.yanlisdefteri.imaging.ops.withMats
import com.yanlisdefteri.imaging.text.Blob
import com.yanlisdefteri.imaging.text.LineLinker
import com.yanlisdefteri.imaging.text.blobs
import com.yanlisdefteri.imaging.text.glyphs
import com.yanlisdefteri.imaging.text.inkMask
import com.yanlisdefteri.imaging.text.textScale
import org.opencv.core.Mat
import org.opencv.core.Rect

// print taken from afar needs every pixel, so only larger than usual photos are shrunk
private const val WORKING_SIDE = 4000.0
private const val MIN_LINE = 6
private const val MIN_VOTES = 2
private const val MIN_SHARE = 0.05

/** The text lines of one quarter turn of the ink mask. */
private class Reading(
    val mask: Mat,
    val lines: List<List<Blob>>,
) {
    val letters: Int = lines.sumOf { it.size }
}

private fun read(mask: Mat): Reading {
    val letters = glyphs(blobs(mask))
    val lines = LineLinker(letters).link(minLength = MIN_LINE).map { line -> line.map { letters[it] } }
    return Reading(mask, lines)
}

/** Clockwise quarter turns that make the text upright; 0 when the evidence is weak. */
fun quarterTurnsOf(bgr: Mat): Int =
    withMats { m ->
        val gray = m.track(toGray(bgr))
        val scale = minOf(textScale(gray), WORKING_SIDE / maxOf(gray.cols(), gray.rows()))
        val small = m.track(resized(gray, scale))
        val w = small.cols()
        val h = small.rows()
        if (w < 64 || h < 64) return@withMats 0
        val center = m.track(small.submat(Rect(w / 8, h / 8, w * 3 / 4, h * 3 / 4)))
        val mask = m.track(inkMask(center))
        val level = read(mask)
        val upended = read(m.track(rotateQuarter(mask, 1)))
        val axis = if (level.letters >= upended.letters) 0 else 1
        val best = if (axis == 0) level else upended
        val lean = leanOf(best.mask.bytes(), best.mask.cols(), best.mask.rows(), best.lines)
        when {
            lean.votes >= MIN_VOTES && lean.share >= MIN_SHARE -> axis
            lean.votes <= -MIN_VOTES && lean.share <= -MIN_SHARE -> axis + 2
            else -> 0
        }
    }
