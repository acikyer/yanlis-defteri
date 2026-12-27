// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.quality

import com.yanlisdefteri.imaging.ops.Mats
import com.yanlisdefteri.imaging.ops.bytes
import com.yanlisdefteri.imaging.ops.percentile
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.imgproc.Imgproc

// just past the edge of a mirror-like spot lies ordinary paper; sunlit paper fades out slowly
private const val EDGE_REACH = 17
private val PAPER_BESIDE = 120..225
private const val FEWEST_ERASED = 8
private const val LEFT_SHARE = 0.3

// the lit margin along the binding is a long strip, and an empty answer box a full rectangle: no print to lose there
private const val STRIP = 5.0
private const val FULL = 0.88

/** The area most of the print lies in, leaving out the margins. */
private fun printedArea(
    letters: List<Letter>,
    page: Rect,
): Rect {
    if (letters.size < FEWEST_ERASED) return Rect()
    val xs = letters.map { it.centre.x }.sorted()
    val ys = letters.map { it.centre.y }.sorted()
    val low = letters.size / 20
    val high = letters.size - 1 - low
    val area = Rect(Point(xs[low], ys[low]), Point(xs[high] + 1, ys[high] + 1))
    return Rect(
        Point(maxOf(area.tl().x, 0.0), maxOf(area.tl().y, 0.0)),
        Point(minOf(area.br().x, page.br().x), minOf(area.br().y, page.br().y)),
    )
}

/** A sharply bounded spot amid the print with next to no letters left in it. */
internal fun erasesPrint(
    spot: Spot,
    letters: List<Letter>,
    gray: Mat,
    hot: Mat,
    m: Mats,
): Boolean {
    val print = printedArea(letters, Rect(0, 0, gray.cols(), gray.rows()))
    val covered = overlap(print, spot.box)?.takeIf { mayHidePrint(spot, gray, m) } ?: return false
    val lit = Core.countNonZero(m.track(hot.submat(covered)))
    val bare = print.area() - Core.countNonZero(m.track(hot.submat(print)))
    val (inside, outside) = letters.partition { Imgproc.pointPolygonTest(spot.hull, it.centre, false) >= 0 }
    val expected = lit * outside.size / maxOf(1.0, bare)
    return expected >= FEWEST_ERASED && inside.size < LEFT_SHARE * expected && isSharp(spot, gray, hot, m)
}

private fun overlap(
    a: Rect,
    b: Rect,
): Rect? {
    val left = maxOf(a.x, b.x)
    val top = maxOf(a.y, b.y)
    val right = minOf(a.x + a.width, b.x + b.width)
    val bottom = minOf(a.y + a.height, b.y + b.height)
    return if (right > left && bottom > top) Rect(left, top, right - left, bottom - top) else null
}

private fun mayHidePrint(
    spot: Spot,
    gray: Mat,
    m: Mats,
): Boolean {
    val tight = tightSize(spot, m)
    val box = spot.box
    // the frame cuts a round spot straight
    val cut = box.x <= 1 || box.y <= 1 || box.x + box.width >= gray.cols() - 1 || box.y + box.height >= gray.rows() - 1
    return tight.lengthwise() <= STRIP && (cut || Imgproc.contourArea(spot.outline) <= FULL * tight.area())
}

private fun isSharp(
    spot: Spot,
    gray: Mat,
    hot: Mat,
    m: Mats,
): Boolean {
    val reach = EDGE_REACH / 2 + 1
    val wide = Rect(spot.box.x - reach, spot.box.y - reach, spot.box.width + 2 * reach, spot.box.height + 2 * reach)
    val near = overlap(wide, Rect(0, 0, gray.cols(), gray.rows())) ?: return false
    val ring = m.mat()
    Imgproc.dilate(m.track(hot.submat(near)), ring, m.track(Mat.ones(EDGE_REACH, EDGE_REACH, hot.type())))
    val inner = m.mat()
    Imgproc.dilate(m.track(hot.submat(near)), inner, m.track(Mat.ones(EDGE_REACH - 6, EDGE_REACH - 6, hot.type())))
    val outer = ring.bytes()
    val skip = inner.bytes()
    val beside = m.track(gray.submat(near)).bytes().filterIndexed { i, _ -> outer[i].toInt() != 0 && skip[i].toInt() == 0 }
    return beside.isNotEmpty() && percentile(beside.toByteArray(), 0.5) in PAPER_BESIDE
}
