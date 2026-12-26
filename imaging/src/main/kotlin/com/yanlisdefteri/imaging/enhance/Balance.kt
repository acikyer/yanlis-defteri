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

/** Per channel gains that turn the brightest (bare paper) pixels neutral, or null when they already are. */
private fun gainsOf(pixels: ByteArray): DoubleArray? {
    val n = pixels.size / 3
    val level =
        ByteArray(n) {
            maxOf(pixels[3 * it].toInt() and 0xff, pixels[3 * it + 1].toInt() and 0xff, pixels[3 * it + 2].toInt() and 0xff).toByte()
        }
    val top = percentile(level, 0.8)
    val chosen = (0 until n).filter { (level[it].toInt() and 0xff) >= top }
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
