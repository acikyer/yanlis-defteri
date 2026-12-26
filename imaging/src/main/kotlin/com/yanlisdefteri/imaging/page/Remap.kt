// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.page

import com.yanlisdefteri.imaging.ops.releaseOnFailure
import com.yanlisdefteri.imaging.ops.withMats
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

private const val GRID = 16
private const val BAND = 256

/** Page rectangle rendered at [scale] pixels per page unit. */
class PageWindow(
    val left: Double,
    val top: Double,
    val width: Int,
    val height: Int,
    val scale: Double,
) {
    fun u(x: Double): Double = left + x / scale

    fun v(y: Double): Double = top + y / scale
}

/** Samples [source] on the flattened page, band by band to keep memory low; caller owns the result. */
fun renderPage(
    source: Mat,
    pose: PageModel.Pose,
    window: PageWindow,
    method: Int = Imgproc.INTER_CUBIC,
    border: Int = Core.BORDER_REPLICATE,
): Mat {
    val cols = window.width / GRID + 2
    val rows = window.height / GRID + 2
    val gridX = FloatArray(cols * rows)
    val gridY = FloatArray(cols * rows)
    val pixel = DoubleArray(2)
    for (r in 0 until rows) {
        for (c in 0 until cols) {
            pose.forward(window.u(c * GRID.toDouble()), window.v(r * GRID.toDouble()), pixel)
            gridX[r * cols + c] = pixel[0].toFloat()
            gridY[r * cols + c] = pixel[1].toFloat()
        }
    }
    return withMats { m ->
        val coarse = m.track(coarseMap(gridX, rows, cols)) to m.track(coarseMap(gridY, rows, cols))
        val out = Mat(window.height, window.width, source.type())
        out.releaseOnFailure { renderBands(source, out, coarse, method, border) }
        out
    }
}

private fun renderBands(
    source: Mat,
    out: Mat,
    coarse: Pair<Mat, Mat>,
    method: Int,
    border: Int,
) {
    var top = 0
    while (top < out.rows()) {
        val height = minOf(BAND, out.rows() - top)
        val mapX = bandMap(coarse.first, out.cols(), top, height)
        val mapY = bandMap(coarse.second, out.cols(), top, height)
        val target = out.submat(top, top + height, 0, out.cols())
        Imgproc.remap(source, target, mapX, mapY, method, border, Scalar(255.0, 255.0, 255.0))
        mapX.release()
        mapY.release()
        target.release()
        top += height
    }
}

private fun coarseMap(
    grid: FloatArray,
    rows: Int,
    cols: Int,
): Mat {
    val out = Mat(rows, cols, CvType.CV_32F)
    out.put(0, 0, grid)
    return out
}

/** Bilinear upsampling of the coarse map; sixteenths fall exactly on OpenCV's interpolation weights. */
private fun bandMap(
    coarse: Mat,
    width: Int,
    top: Int,
    height: Int,
): Mat {
    val step = 1.0 / GRID
    val matrix = Mat(2, 3, CvType.CV_64F)
    matrix.put(0, 0, step, 0.0, 0.0, 0.0, step, top * step)
    val out = Mat()
    val flags = Imgproc.INTER_LINEAR or Imgproc.WARP_INVERSE_MAP
    Imgproc.warpAffine(coarse, out, matrix, Size(width.toDouble(), height.toDouble()), flags)
    matrix.release()
    return out
}
