// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.pipeline

import com.yanlisdefteri.imaging.block.Found
import com.yanlisdefteri.imaging.ops.withMats
import org.opencv.core.Mat
import org.opencv.core.Point
import org.opencv.core.Rect

/** Without a page model but with four corners: the corrected quad, trimmed to the question at [asked]. */
fun cornerBlock(
    bgr: Mat,
    corners: List<Point>,
    asked: List<Point>?,
): Flat =
    withCorrected(bgr, corners) { flat, warp ->
        val polygon = asked?.let { warp.map(it) } ?: cornersOf(flat.cols(), flat.rows())
        val found = blockOrHint(flat, polygon)
        val block = Found(inside(found.box, flat), found.rules, found.kept)
        cut(flat, block, textStats(flat).height, warp.scale)
    }

/** The corrected quad as it is, or exactly the part of it that [asked] covers. */
fun cornerCrop(
    bgr: Mat,
    corners: List<Point>,
    asked: List<Point>?,
): Flat =
    withCorrected(bgr, corners) { flat, warp ->
        val part = asked?.let { boundsOf(warp.map(it), flat.cols(), flat.rows()) }
        val image = part?.let { flat.submat(it).clone() } ?: flat.clone()
        Flat(image, null, warp.scale, false)
    }

private fun <T> withCorrected(
    bgr: Mat,
    corners: List<Point>,
    block: (Mat, Warp) -> T,
): T =
    withMats { m ->
        val warp = warpOf(corners)
        try {
            block(m.track(warp.render(bgr)), warp)
        } finally {
            warp.release()
        }
    }

private fun inside(
    rect: Rect,
    plane: Mat,
): Rect {
    val x = rect.x.coerceIn(0, plane.cols() - 1)
    val y = rect.y.coerceIn(0, plane.rows() - 1)
    return Rect(x, y, rect.width.coerceIn(1, plane.cols() - x), rect.height.coerceIn(1, plane.rows() - y))
}
