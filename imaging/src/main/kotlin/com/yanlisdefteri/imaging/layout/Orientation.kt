// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.layout

import com.yanlisdefteri.imaging.ops.resized
import com.yanlisdefteri.imaging.ops.rotateQuarter
import com.yanlisdefteri.imaging.ops.toGray
import com.yanlisdefteri.imaging.ops.withMats
import com.yanlisdefteri.imaging.text.Blob
import com.yanlisdefteri.imaging.text.LineLinker
import com.yanlisdefteri.imaging.text.baseline
import com.yanlisdefteri.imaging.text.glyphsOf
import com.yanlisdefteri.imaging.text.textScale
import org.opencv.core.Mat
import org.opencv.core.Rect

private const val WORKING_SIDE = 3000.0

private class Reading(
    val letters: Int,
    val evenness: Int,
)

/** Upright Latin text has an even baseline and ragged tops, unlike upside down text. */
private fun balance(
    glyphs: List<Blob>,
    line: IntArray,
): Int {
    val members = line.map { glyphs[it] }
    val all = IntArray(members.size) { it }
    val bottom = baseline(members, all)
    val top = baseline(members.map { it.copy(y = -(it.y + it.h)) }, all)
    return if (bottom == null || top == null) 0 else bottom.x.size - top.x.size
}

private fun read(
    gray: Mat,
    turns: Int,
): Reading {
    val turned = rotateQuarter(gray, turns)
    val glyphs = glyphsOf(turned)
    turned.release()
    val lines = LineLinker(glyphs).link(minLength = 12)
    return Reading(lines.sumOf { it.size }, lines.sumOf { balance(glyphs, it) })
}

/** Clockwise quarter turns that make the text upright; 0 when there is no evidence. */
fun quarterTurnsOf(bgr: Mat): Int =
    withMats { m ->
        val gray = m.track(toGray(bgr))
        val scale = minOf(textScale(gray), WORKING_SIDE / maxOf(gray.cols(), gray.rows()))
        val small = m.track(resized(gray, scale))
        val w = small.cols()
        val h = small.rows()
        if (w < 64 || h < 64) return@withMats 0
        val center = m.track(small.submat(Rect(w / 8, h / 8, w * 3 / 4, h * 3 / 4)))
        val readings = List(4) { read(center, it) }
        val axis = if (readings[0].letters + readings[2].letters >= readings[1].letters + readings[3].letters) 0 else 1
        val first = readings[axis]
        val second = readings[axis + 2]
        when {
            first.letters + second.letters == 0 -> 0
            first.evenness >= second.evenness -> axis
            else -> axis + 2
        }
    }
