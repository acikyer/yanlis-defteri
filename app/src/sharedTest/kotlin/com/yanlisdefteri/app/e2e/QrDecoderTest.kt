package com.yanlisdefteri.app.e2e

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.pdf.QrDecoder
import com.yanlisdefteri.app.testing.pdf.drawQr
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QrDecoderTest {
    private fun page(): Bitmap = Bitmap.createBitmap(600, 800, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }

    @Test
    fun everyCodeOnAPageIsRead() {
        val bitmap = page()
        Canvas(bitmap).apply {
            drawQr("soru:17", 40f, 40f, cell = 6f)
            drawQr("soru:42", 350f, 500f, cell = 6f)
        }

        assertEquals(listOf("soru:17", "soru:42"), QrDecoder.decode(bitmap).sorted())
    }

    @Test
    fun blankPageHasNoCode() {
        assertEquals(emptyList<String>(), QrDecoder.decode(page()))
    }
}
