package com.yanlisdefteri.app.processing.editor

import org.opencv.core.Mat
import org.opencv.core.MatOfByte
import org.opencv.core.MatOfInt
import org.opencv.core.Size
import org.opencv.imgcodecs.Imgcodecs
import org.opencv.imgproc.Imgproc
import java.io.IOException
import kotlin.math.roundToInt

internal fun encodeImage(
    image: Mat,
    extension: String,
    vararg parameters: Int,
): ByteArray {
    val buffer = MatOfByte()
    val options = MatOfInt()
    try {
        if (parameters.isNotEmpty()) options.fromArray(*parameters)
        if (!Imgcodecs.imencode(".$extension", image, buffer, options)) throw IOException("Görüntü kodlanamadı")
        return buffer.toArray()
    } finally {
        buffer.release()
        options.release()
    }
}

/** Uzun kenarı [longSide] değerini aşan görüntüyü küçültüp JPEG yapar. */
internal fun scaledJpeg(
    image: Mat,
    longSide: Int,
    quality: Int,
): ByteArray {
    val scale = longSide.toDouble() / maxOf(image.cols(), image.rows())
    if (scale >= 1) return encodeImage(image, "jpg", Imgcodecs.IMWRITE_JPEG_QUALITY, quality)
    val small = Mat()
    try {
        val size =
            Size(
                maxOf(1, (image.cols() * scale).roundToInt()).toDouble(),
                maxOf(1, (image.rows() * scale).roundToInt()).toDouble(),
            )
        Imgproc.resize(image, small, size, 0.0, 0.0, Imgproc.INTER_AREA)
        return encodeImage(small, "jpg", Imgcodecs.IMWRITE_JPEG_QUALITY, quality)
    } finally {
        small.release()
    }
}

/** Yapay zekâya giden kopyaların boyutu ve kalitesi. */
internal const val VISION_LONG_SIDE = 1600
internal const val VISION_QUALITY = 85
