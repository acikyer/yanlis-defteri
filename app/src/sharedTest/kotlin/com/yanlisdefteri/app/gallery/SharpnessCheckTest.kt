package com.yanlisdefteri.app.gallery

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.drawPaper
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class SharpnessCheckTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val check = PhotoSharpnessCheck(context)

    private fun save(
        bitmap: Bitmap,
        name: String,
    ): Uri {
        val file = File(context.cacheDir, "$name.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        return Uri.fromFile(file)
    }

    // Küçültüp geri büyütmek odak kaçmasını taklit eder.
    private fun blur(bitmap: Bitmap): Bitmap {
        val small = Bitmap.createScaledBitmap(bitmap, bitmap.width / 10, bitmap.height / 10, true)
        return Bitmap.createScaledBitmap(small, bitmap.width, bitmap.height, true)
    }

    @Test
    fun sharpPageIsNotBlurryAtFullPhoneResolution() =
        runTest {
            assertEquals(false, check.isBlurry(save(drawPaper(2400, 3200, 1), "sharp")))
        }

    @Test
    fun smearedPageIsBlurry() =
        runTest {
            assertEquals(true, check.isBlurry(save(blur(drawPaper(1200, 1600, 1)), "blurred")))
        }

    @Test
    fun emptyWhitePageIsNotCalledBlurry() =
        runTest {
            val blank = Bitmap.createBitmap(900, 1200, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }

            assertEquals(false, check.isBlurry(save(blank, "blank")))
        }

    @Test
    fun unreadableFileGivesNull() =
        runTest {
            assertNull(check.isBlurry(Uri.fromFile(File(context.cacheDir, "yok.jpg"))))
        }
}
