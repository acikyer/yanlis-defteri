// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.enhance

import com.yanlisdefteri.imaging.ops.Mats
import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.percentile
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc

private const val FILL_DEPTH = 0.94
private const val FILL_FLOOR = 0.5

private fun square(
    m: Mats,
    size: Int,
): Mat = m.track(Mat.ones(size, size, CvType.CV_8U))

/** Level areas of the same tone, with the step around them: fills alike, which are not the paper around. */
private fun siblingsOf(
    tone: Mat,
    level: Mat,
    own: Int,
    m: Mats,
): ByteArray {
    val alike = m.mat()
    val spread = (1 - FILL_DEPTH) * own
    Core.inRange(tone, Scalar(own - spread), Scalar(own + spread), alike)
    Core.bitwise_and(alike, level, alike)
    Imgproc.dilate(alike, alike, square(m, 5))
    return alike.bytes()
}

/** Darker than what surrounds most of it, unlike paper seen between lines. */
internal fun isFill(
    region: Mat,
    tone: Mat,
    level: Mat,
    m: Mats,
): Boolean {
    val outer = m.mat()
    Imgproc.dilate(region, outer, square(m, 17))
    val inner = m.mat()
    Imgproc.dilate(region, inner, square(m, 7))
    Core.subtract(outer, inner, outer)
    val ring = outer.bytes()
    val inside = region.bytes()
    val values = tone.bytes()

    fun median(mask: ByteArray): Int {
        val chosen = ByteArray(mask.count { it.toInt() != 0 })
        var at = 0
        for (i in mask.indices) if (mask[i].toInt() != 0) chosen[at++] = values[i]
        return if (at == 0) 0 else percentile(chosen, 0.5)
    }
    val own = median(inside)
    val siblings = siblingsOf(tone, level, own, m)
    for (i in ring.indices) if (siblings[i].toInt() != 0) ring[i] = 0
    val around = median(ring)
    return own < FILL_DEPTH * around && own > FILL_FLOOR * around
}

/** Gives the letter sized holes of a fill to it in [filled], or print on it gets the levels of bare paper. */
internal fun closeLetterGaps(
    kept: Mat,
    filled: Mat,
    letter: Double,
    m: Mats,
) {
    val any = m.mat()
    Core.compare(kept, Scalar(0.0), any, Core.CMP_GT)
    val contours = ArrayList<MatOfPoint>()
    val tree = m.mat()
    Imgproc.findContours(any, contours, tree, Imgproc.RETR_CCOMP, Imgproc.CHAIN_APPROX_SIMPLE)
    contours.forEach { m.track(it) }
    contours.forEachIndexed { i, contour ->
        val hole = tree.get(0, i)[3] >= 0
        val box = Imgproc.boundingRect(contour)
        if (hole && minOf(box.width, box.height) <= letter) {
            val edge = contour.toArray().first()
            val id = kept.get(edge.y.toInt(), edge.x.toInt())[0]
            Imgproc.drawContours(filled, contours, i, Scalar(id), -1)
        }
    }
}
