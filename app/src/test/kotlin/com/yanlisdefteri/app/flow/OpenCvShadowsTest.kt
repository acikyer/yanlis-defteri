package com.yanlisdefteri.app.flow

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertArrayEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.Mat

@RunWith(AndroidJUnit4::class)
class OpenCvShadowsTest {
    @Test
    fun aRedPixelLandsInTheRedChannel() {
        OpenCVLoader.initLocal()
        val bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val mat = Mat()

        Utils.bitmapToMat(bitmap, mat)

        assertArrayEquals(doubleArrayOf(255.0, 0.0, 0.0, 255.0), mat.get(0, 0), 0.0)
        mat.release()
    }
}
