// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.enhance

import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.percentile
import com.yanlisdefteri.imaging.ops.resized
import com.yanlisdefteri.imaging.ops.withMats
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.Scalar

private const val SAMPLE = 0.25
private const val NOTICEABLE = 1.08
private const val STRONGEST = 2.2
private const val LIT_SHARE = 0.7
private const val BROAD = 0.08
private const val SAME_TINT = 16

/** How far from neutral a pixel is, 0 to 255. */
private fun saturationOf(
    pixels: ByteArray,
    i: Int,
): Int {
    val max = brightest(pixels, i)
    val min = minOf(pixels[3 * i].toInt() and 0xff, pixels[3 * i + 1].toInt() and 0xff, pixels[3 * i + 2].toInt() and 0xff)
    return (max - min) * 255 / maxOf(max, 1)
}

/**
 * The bright pixels of the least coloured broad group. Light and tinted paper colour everything alike,
 * so anything clearly more coloured than that group is print, however bright.
 */
private fun paperPixels(pixels: ByteArray): IntArray {
    val level = ByteArray(pixels.size / 3) { brightest(pixels, it).toByte() }
    // low enough to reach the paper on the shaded side of the page
    val floor = LIT_SHARE * percentile(level, 0.8)
    val bright = level.indices.filter { (level[it].toInt() and 0xff) >= floor }.toIntArray()
    val saturation = ByteArray(bright.size) { saturationOf(pixels, bright[it]).toByte() }
    val limit = percentile(saturation, BROAD) + SAME_TINT
    return bright.filterIndexed { at, _ -> (saturation[at].toInt() and 0xff) <= limit }.toIntArray()
}

/** Per channel gains that turn bare paper neutral, or null when it already is. */
private fun gainsOf(pixels: ByteArray): DoubleArray? {
    val chosen = paperPixels(pixels)
    val cast = IntArray(3) { c -> percentile(ByteArray(chosen.size) { pixels[3 * chosen[it] + c] }, 0.5) }
    val peak = cast.max().toDouble()
    val gains = DoubleArray(3) { minOf(STRONGEST, peak / maxOf(1, cast[it])) }
    return gains.takeIf { it.max() >= NOTICEABLE }
}

/** Removes the colour of the light and of tinted paper, so colour thresholds hold under any lamp; caller owns it. */
fun balanced(bgr: Mat): Mat =
    withMats { m ->
        val small = m.track(resized(bgr, SAMPLE))
        val gains = gainsOf(small.bytes())
        val out = Mat()
        if (gains == null) bgr.copyTo(out) else Core.multiply(bgr, Scalar(gains), out)
        out
    }
