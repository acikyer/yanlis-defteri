// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.hash

import com.yanlisdefteri.imaging.ops.median
import com.yanlisdefteri.imaging.ops.toGray
import com.yanlisdefteri.imaging.ops.withMats
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

private const val SIDE = 64
private const val KEPT = 16

/** 256 bit perceptual hash of the inked area: the signs of its low DCT frequencies. */
fun perceptualHash(image: Mat): ByteArray =
    withMats { m ->
        require(!image.empty()) { "Görüntü boş" }
        val gray = m.track(toGray(image))
        val ink = m.mat()
        Imgproc.threshold(gray, ink, 0.0, 255.0, Imgproc.THRESH_BINARY_INV or Imgproc.THRESH_OTSU)
        val inked = if (Core.countNonZero(ink) > 0) m.track(gray.submat(Imgproc.boundingRect(ink))) else gray
        val small = m.mat()
        Imgproc.resize(inked, small, Size(SIDE.toDouble(), SIDE.toDouble()), 0.0, 0.0, Imgproc.INTER_AREA)
        small.convertTo(small, CvType.CV_32F)
        val spectrum = m.mat()
        Core.dct(small, spectrum)
        val values = DoubleArray(KEPT * KEPT) { spectrum.get(it / KEPT, it % KEPT)[0] }
        values[0] = 0.0
        val middle = median(values)
        val out = ByteArray(KEPT * KEPT / 8)
        values.forEachIndexed { i, v ->
            if (v > middle) out[i / 8] = (out[i / 8].toInt() or (1 shl (i % 8))).toByte()
        }
        out
    }

/** 1 for identical hashes, about 0.5 for unrelated ones. */
fun hashSimilarity(
    a: ByteArray,
    b: ByteArray,
): Double {
    require(a.size == b.size && a.isNotEmpty()) { "Özet boyutları uyuşmuyor" }
    val different = a.indices.sumOf { Integer.bitCount((a[it].toInt() xor b[it].toInt()) and 0xff) }
    return 1 - different.toDouble() / (a.size * 8)
}
