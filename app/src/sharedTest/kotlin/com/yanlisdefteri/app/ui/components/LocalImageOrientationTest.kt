package com.yanlisdefteri.app.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.exifinterface.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class LocalImageOrientationTest {
    private val cache get() = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir

    @Test
    fun allExifOrientationsAreApplied() {
        // Sol üst, sağ üst, sol alt, sağ alt köşelerde beklenen renkler.
        val expected =
            mapOf(
                ExifInterface.ORIENTATION_NORMAL to "RGBY",
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL to "GRYB",
                ExifInterface.ORIENTATION_ROTATE_180 to "YBGR",
                ExifInterface.ORIENTATION_FLIP_VERTICAL to "BYRG",
                ExifInterface.ORIENTATION_TRANSPOSE to "RBGY",
                ExifInterface.ORIENTATION_ROTATE_90 to "BRYG",
                ExifInterface.ORIENTATION_TRANSVERSE to "YGBR",
                ExifInterface.ORIENTATION_ROTATE_270 to "GYRB",
            )

        expected.forEach { (orientation, corners) ->
            val bitmap = checkNotNull(decodeSampledBitmap(quadrants(orientation), 200, 200))

            assertEquals("yön $orientation", corners, corners(bitmap))
        }
    }

    private fun quadrants(orientation: Int): String {
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        listOf(Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW).forEachIndexed { index, color ->
            val left = (index % 2) * 32f
            val top = (index / 2) * 32f
            canvas.drawRect(left, top, left + 32f, top + 32f, Paint().apply { this.color = color })
        }
        val file = File(cache, "yon$orientation.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 100, it) }
        ExifInterface(file.absolutePath).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
            saveAttributes()
        }
        return file.absolutePath
    }

    private fun corners(bitmap: Bitmap): String =
        listOf(16 to 16, 48 to 16, 16 to 48, 48 to 48).joinToString("") { (x, y) ->
            val pixel = bitmap.getPixel(x, y)
            val red = Color.red(pixel) > 128
            val green = Color.green(pixel) > 128
            when {
                red && green -> "Y"
                red -> "R"
                green -> "G"
                else -> "B"
            }
        }
}
