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
        val source = bitmap.takeIf { it.config == Bitmap.Config.ARGB_8888 } ?: bitmap.copy(Bitmap.Config.ARGB_8888, false)
        // ARGB_8888 bellekte RGBA sırasındadır; Android'deki dönüşümle aynı baytlar.
        val pixels = ByteBuffer.allocate(source.byteCount).also(source::copyPixelsToBuffer)
        mat.create(source.height, source.width, CvType.CV_8UC4)
        mat.put(0, 0, pixels.array())
    }
}
