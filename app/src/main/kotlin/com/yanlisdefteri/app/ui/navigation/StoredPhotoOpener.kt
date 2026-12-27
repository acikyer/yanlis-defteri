package com.yanlisdefteri.app.ui.navigation

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import com.yanlisdefteri.app.processing.editor.DecodedPhoto
import com.yanlisdefteri.app.processing.editor.decodePhoto
import com.yanlisdefteri.app.processing.editor.produce
import com.yanlisdefteri.app.processing.editor.sampleSizeFor
import com.yanlisdefteri.app.ui.edit.PhotoOpener
import com.yanlisdefteri.imaging.PhotoInput
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.opencv.core.CvType
import org.opencv.core.Mat
import java.io.File
import java.io.IOException

private const val QUARTER = 90f
private const val HALF = 180f
private const val STRIP_ROWS = 256
private const val CHANNELS = 3
private const val GREEN_SHIFT = 8
private const val RED_SHIFT = 16

/** Sonuç teslim edilemezse Mat bırakılır. */
private class Opened(
    val input: PhotoInput,
) : AutoCloseable {
    override fun close() = input.bgr.release()
}

internal class StoredPhotoOpener(
    private val loadOpenCv: () -> Unit,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val cpu: CoroutineDispatcher = Dispatchers.Default,
) : PhotoOpener {
    override suspend fun open(
        originalPath: String,
        maxEdge: Int?,
    ): PhotoInput {
        val decoded =
            withContext(io) {
                val file = File(originalPath)
                // Tam boyda arka plan işlemeyle aynı piksel ölçüsü çıkmalı.
                if (maxEdge == null) decodePhoto(file) else decodeSmall(file, maxEdge)
            }
        return try {
            cpu
                .produce {
                    loadOpenCv()
                    Opened(PhotoInput(bgrOf(decoded.bitmap), decoded.focal35mm))
                }.input
        } finally {
            decoded.bitmap.recycle()
        }
    }
}

private fun decodeSmall(
    file: File,
    maxEdge: Int,
): DecodedPhoto {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    val longSide = maxOf(bounds.outWidth, bounds.outHeight)
    if (longSide <= 0) throw IOException("Fotoğraf açılamadı")
    var sample = sampleSizeFor(bounds.outWidth, bounds.outHeight)
    while (longSide / (sample * 2) >= maxEdge) sample *= 2
    val options =
        BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
    val decoded = BitmapFactory.decodeFile(file.path, options) ?: throw IOException("Fotoğraf açılamadı")
    var turned: Bitmap? = null
    try {
        val exif = ExifInterface(file)
        val matrix = orientationOf(exif)
        val scale = maxEdge.toFloat() / maxOf(decoded.width, decoded.height)
        if (scale < 1) matrix.postScale(scale, scale)
        turned = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        val focal = exif.getAttributeInt(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, 0)
        return DecodedPhoto(turned, focal.takeIf { it > 0 }?.toDouble())
    } finally {
        if (turned !== decoded) decoded.recycle()
    }
}

private fun orientationOf(exif: ExifInterface): Matrix {
    val matrix = Matrix()
    when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(HALF)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> matrix.apply { setRotate(QUARTER) }.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(QUARTER)
        ExifInterface.ORIENTATION_TRANSVERSE -> matrix.apply { setRotate(-QUARTER) }.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-QUARTER)
    }
    return matrix
}

// Şerit şerit çevrilir ki büyük fotoğrafın ikinci bir tam kopyası Java belleğine alınmasın.
private fun bgrOf(bitmap: Bitmap): Mat {
    val width = bitmap.width
    val bgr = Mat(bitmap.height, width, CvType.CV_8UC3)
    var filled = false
    try {
        val pixels = IntArray(width * STRIP_ROWS)
        for (top in 0 until bitmap.height step STRIP_ROWS) {
            val rows = minOf(STRIP_ROWS, bitmap.height - top)
            bitmap.getPixels(pixels, 0, width, 0, top, width, rows)
            val bytes = ByteArray(width * rows * CHANNELS)
            for (index in 0 until width * rows) {
                val color = pixels[index]
                bytes[index * CHANNELS] = color.toByte()
                bytes[index * CHANNELS + 1] = (color shr GREEN_SHIFT).toByte()
                bytes[index * CHANNELS + 2] = (color shr RED_SHIFT).toByte()
            }
            bgr.put(top, 0, bytes)
        }
        filled = true
        return bgr
    } finally {
        if (!filled) bgr.release()
    }
}
