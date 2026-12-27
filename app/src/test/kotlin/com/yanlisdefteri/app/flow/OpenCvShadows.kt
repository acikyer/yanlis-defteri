package com.yanlisdefteri.app.flow

import android.graphics.Bitmap
import nu.pattern.OpenCV
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import java.nio.ByteBuffer

// Android AAR'ının iki yerel köprüsü masaüstünde yoktur; görüntü işleme gerçek OpenCV'de kalır.
@Implements(OpenCVLoader::class)
object ShadowOpenCvLoader {
    @JvmStatic
    @Implementation
    fun initLocal(): Boolean {
        OpenCV.loadLocally()
        return true
    }
}

@Implements(Utils::class)
object ShadowOpenCvUtils {
    @JvmStatic
    @Implementation
    fun bitmapToMat(
        bitmap: Bitmap,
        mat: Mat,
    ) {
        // copyPixelsToBuffer Robolectric'te BGRA verir; Android'deki RGBA sırası getPixels ile kurulur.
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val bytes = ByteBuffer.allocate(pixels.size * Int.SIZE_BYTES)
        pixels.forEach { bytes.putInt(it.rotateLeft(Byte.SIZE_BITS)) }
        mat.create(bitmap.height, bitmap.width, CvType.CV_8UC4)
        mat.put(0, 0, bytes.array())
    }
}
