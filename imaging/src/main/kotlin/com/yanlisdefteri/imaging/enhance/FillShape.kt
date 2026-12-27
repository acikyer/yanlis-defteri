// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.enhance

import com.yanlisdefteri.imaging.ops.Mats
import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.percentile
import com.yanlisdefteri.imaging.ops.withMats
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc

private const val FILL_DEPTH = 0.94
private const val FILL_FLOOR = 0.5

// paper in uneven light stays above this; only clearly darker areas are trusted without a look around them
private const val CLEAR_DEPTH = 0.88
private const val PAPER_REACH = 5.0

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

private fun median(
    mask: ByteArray,
    values: ByteArray,
): Int {
    val chosen = ByteArray(mask.count { it.toInt() != 0 })
    var at = 0
    for (i in mask.indices) if (mask[i].toInt() != 0) chosen[at++] = values[i]
    return if (at == 0) 0 else percentile(chosen, 0.5)
}

/** The brightest tone far around: the paper, however much of the near surroundings other fills take. */
internal fun paperPeak(
    tone: Mat,
    textHeight: Double,
    m: Mats,
): Mat {
    val out = m.mat()
    Imgproc.dilate(tone, out, square(m, (textHeight * PAPER_REACH).toInt() or 1))
    return out
}

/** 255 where [tone] is darker than the paper, though not as dark as ink. */
internal fun dimmerThanPaper(
    tone: Mat,
    peak: Mat,
    m: Mats,
): Mat {
    val limit = m.mat()
    Core.multiply(peak, Scalar(CLEAR_DEPTH), limit)
    val out = m.mat()
    Core.compare(tone, limit, out, Core.CMP_LT)
    Core.multiply(peak, Scalar(FILL_FLOOR), limit)
    val above = m.mat()
    Core.compare(tone, limit, above, Core.CMP_GT)
    Core.bitwise_and(out, above, out)
    return out
}

/** Clearly darker than the paper far around or, when [wide] enough to judge, than most of what is next to it. */
internal fun isFill(
    region: Mat,
    page: Flatness,
    wide: Boolean,
    m: Mats,
): Boolean {
    val inside = region.bytes()
    // a submatrix is not continuous, so it is copied before reading
    val values = m.track(page.tone.clone()).bytes()
    val own = median(inside, values)
    val paper = median(inside, m.track(page.peak.clone()).bytes())
    val clear = own < CLEAR_DEPTH * paper
    return own > FILL_FLOOR * paper && (clear || (wide && darkerThanNear(region, page, own, values, m)))
}

private fun darkerThanNear(
    region: Mat,
    page: Flatness,
    own: Int,
    values: ByteArray,
    m: Mats,
): Boolean {
    val outer = m.mat()
    Imgproc.dilate(region, outer, square(m, 17))
    val near = m.mat()
    Imgproc.dilate(region, near, square(m, 7))
    Core.subtract(outer, near, outer)
    val ring = outer.bytes()
    val siblings = siblingsOf(page.tone, page.level, own, m)
    for (i in ring.indices) if (siblings[i].toInt() != 0) ring[i] = 0
    return own < FILL_DEPTH * median(ring, values)
}

/**
 * Gives the letter sized holes of a fill to it in [filled], or print on it gets the levels of bare paper.
 * A larger hole gives it only what is [dim], such as the counters of white letters that touch.
 */
internal fun closeLetterGaps(
    kept: Mat,
    filled: Mat,
    letter: Double,
    dim: Mat,
    m: Mats,
) {
    val any = m.mat()
    Core.compare(kept, Scalar(0.0), any, Core.CMP_GT)
    val contours = ArrayList<MatOfPoint>()
    val tree = m.mat()
    Imgproc.findContours(any, contours, tree, Imgproc.RETR_CCOMP, Imgproc.CHAIN_APPROX_SIMPLE)
    contours.forEach { m.track(it) }
    contours.forEachIndexed { i, contour ->
        if (tree.get(0, i)[3] >= 0) {
            val box = Imgproc.boundingRect(contour)
            val edge = contour.toArray().first()
            val id = Scalar(kept.get(edge.y.toInt(), edge.x.toInt())[0])
            if (minOf(box.width, box.height) <= letter) {
                Imgproc.drawContours(filled, contours, i, id, -1)
            } else {
                giveDim(m.track(filled.submat(box)), m.track(dim.submat(box)), contour, id)
            }
        }
    }
}

private fun giveDim(
    filled: Mat,
    dim: Mat,
    hole: MatOfPoint,
    id: Scalar,
) = withMats { m ->
    val inside = m.track(Mat.zeros(filled.size(), CvType.CV_8U))
    val box = Imgproc.boundingRect(hole)
    val shifted = m.track(MatOfPoint())
    Core.add(hole, Scalar(-box.x.toDouble(), -box.y.toDouble()), shifted)
    Imgproc.fillPoly(inside, listOf(shifted), Scalar(255.0))
    Core.bitwise_and(inside, dim, inside)
    val bare = m.mat()
    Core.compare(filled, Scalar(0.0), bare, Core.CMP_EQ)
    Core.bitwise_and(inside, bare, inside)
    filled.setTo(id, inside)
}
