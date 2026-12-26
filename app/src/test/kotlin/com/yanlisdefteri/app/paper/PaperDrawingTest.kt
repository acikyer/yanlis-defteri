package com.yanlisdefteri.app.paper

import com.yanlisdefteri.app.paper.draw.ellipsizeSource
import com.yanlisdefteri.app.paper.draw.qrCode
import com.yanlisdefteri.app.paper.export.AssetFontSource
import com.yanlisdefteri.app.paper.export.memoryAsIo
import com.yanlisdefteri.app.paper.pdf.PageCanvas
import com.yanlisdefteri.app.paper.pdf.PdfFont
import com.yanlisdefteri.core.qr.QrPayload
import com.yanlisdefteri.core.sheet.RectMm
import com.yanlisdefteri.core.sheet.SheetMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class PaperDrawingTest {
    private val font = PdfFont(AssetFontSource(context.assets).regular(), "Test", "F1", stemV = 80, objectId = 1)

    private fun shorten(
        text: String,
        widthMm: Float,
    ) = ellipsizeSource(text, font, 7.5f, widthMm)

    @Test
    fun longSourceShortensTheBookAndKeepsTestAndNumber() {
        val text = "Çok Uzun Adlı Bir Matematik Soru Bankası, Test 6, soru 12"

        val shown = shorten(text, 50f)

        assertTrue(shown, shown.startsWith("Çok") && shown.endsWith("…, Test 6, soru 12"))
        assertTrue(font.widthMm(shown, 7.5f) <= 50f)
        assertEquals(text, shorten(text, 200f))
    }

    @Test
    fun sourceWithoutNumberOrBookStillFits() {
        assertTrue(shorten("Çok Uzun Adlı Bir Matematik Soru Bankası, Test 6", 40f).endsWith("…, Test 6"))
        listOf("soru 12, soru 13, soru 14", "Tek parçalı çok uzun bir kitap adı").forEach {
            val shown = shorten(it, 15f)
            assertTrue(shown, font.widthMm(shown, 7.5f) <= 15f)
        }
    }

    /** 53 baytlık veri L düzeyinde 29 modüldür; sessiz bölgeyle 37 modül 14 mm'ye yayılır. */
    @Test
    fun printedQrModulesAreLargeEnoughToScan() {
        val canvas = PageCanvas()
        val side = SheetMetrics.QR_MM
        canvas.qrCode(QrPayload.encode("123e4567-e89b-12d3-a456-426614174000"), RectMm(0.0, 0.0, side, side))

        val heights =
            String(canvas.bytes(), Charsets.US_ASCII)
                .lines()
                .filter { it.endsWith(" re") }
                .map { it.split(' ')[3].toDouble() }
                .distinct()

        assertEquals(side / 37 * 72 / 25.4, heights.single(), 0.01)
    }

    @Test
    fun outOfMemoryTurnsIntoIoError() {
        val error = assertThrows(IOException::class.java) { memoryAsIo("Bellek yetmedi") { throw OutOfMemoryError() } }

        assertEquals("Bellek yetmedi", error.message)
    }
}
