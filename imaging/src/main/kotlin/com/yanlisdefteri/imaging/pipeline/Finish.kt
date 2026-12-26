// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.pipeline

import com.yanlisdefteri.imaging.ops.Mats
import com.yanlisdefteri.imaging.ops.releaseOnFailure
import com.yanlisdefteri.imaging.ops.toGray
import com.yanlisdefteri.imaging.ops.withMats
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

private const val MARGIN = 0.9
private const val INK = 214.0
private const val FILL = 243.0
private const val CHROMA = 24.0
private const val DIGITAL_PAPER = 252.0

/** Whites out everything that fell outside the crop polygon. */
fun clearOutside(
    image: Mat,
    outline: MatOfPoint,
) = withMats { m ->
    val outside = m.track(Mat(image.rows(), image.cols(), CvType.CV_8U, Scalar(255.0)))
    Imgproc.fillPoly(outside, listOf(outline), Scalar(0.0))
    image.setTo(Scalar(255.0, 255.0, 255.0), outside)
}

/** Everything on [image] that the border trim has to respect; [digital] pages keep every non white pixel. */
private fun contentMask(
    image: Mat,
    textHeight: Double,
    digital: Boolean,
    m: Mats,
): Mat {
    val gray = m.track(toGray(image))
    val tinted = m.track(chromaOf(image, m))
    val out = m.mat()
    if (digital) {
        Imgproc.threshold(gray, out, DIGITAL_PAPER, 255.0, Imgproc.THRESH_BINARY_INV)
        Core.bitwise_or(out, tinted, out)
        return out
    }
    Imgproc.threshold(gray, out, INK, 255.0, Imgproc.THRESH_BINARY_INV)
    Core.bitwise_or(out, tinted, out)
    Imgproc.morphologyEx(out, out, Imgproc.MORPH_OPEN, m.track(Mat.ones(Size(2.0, 2.0), CvType.CV_8U)))
    // light fills are not ink, but they are wide
    val fill = m.mat()
    Imgproc.threshold(gray, fill, FILL, 255.0, Imgproc.THRESH_BINARY_INV)
    val wide = maxOf(3.0, 0.4 * textHeight)
    Imgproc.morphologyEx(fill, fill, Imgproc.MORPH_OPEN, m.track(Mat.ones(Size(wide, wide), CvType.CV_8U)))
    Core.bitwise_or(out, fill, out)
    return out
}

/** 255 where the channels differ enough to be a colour; empty for gray images. */
private fun chromaOf(
    image: Mat,
    m: Mats,
): Mat {
    val out = Mat.zeros(image.size(), CvType.CV_8U)
    if (image.channels() != 3) return out
    val channels = ArrayList<Mat>()
    Core.split(image, channels)
    channels.forEach { m.track(it) }
    val high = m.mat()
    val low = m.mat()
    Core.max(channels[0], channels[1], high)
    Core.max(high, channels[2], high)
    Core.min(channels[0], channels[1], low)
    Core.min(low, channels[2], low)
    Core.subtract(high, low, high)
    Imgproc.threshold(high, out, CHROMA, 255.0, Imgproc.THRESH_BINARY)
    return out
}

/** Cuts empty borders, keeping about 2 mm around the content; takes ownership of [image]. */
fun trimToInk(
    image: Mat,
    textHeight: Double,
    digital: Boolean = false,
): Mat =
    image.releaseOnFailure {
        withMats { m ->
            val content = contentMask(image, textHeight, digital, m)
            if (Core.countNonZero(content) == 0) return@withMats image
            val box = Imgproc.boundingRect(content)
            val pad = (MARGIN * textHeight).toInt().coerceAtLeast(4)
            val out = Mat(box.height + 2 * pad, box.width + 2 * pad, image.type(), Scalar(255.0, 255.0, 255.0))
            out.releaseOnFailure { copyAround(image, out, box, pad, m) }
            image.release()
            out
        }
    }

private fun copyAround(
    image: Mat,
    out: Mat,
    box: Rect,
    pad: Int,
    m: Mats,
) {
    val left = maxOf(0, box.x - pad)
    val top = maxOf(0, box.y - pad)
    val right = minOf(image.cols(), box.x + box.width + pad)
    val bottom = minOf(image.rows(), box.y + box.height + pad)
    val source = m.track(image.submat(top, bottom, left, right))
    val x = left - (box.x - pad)
    val y = top - (box.y - pad)
    source.copyTo(m.track(out.submat(y, y + source.rows(), x, x + source.cols())))
}
