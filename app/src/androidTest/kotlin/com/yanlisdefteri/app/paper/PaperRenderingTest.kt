package com.yanlisdefteri.app.paper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.yanlisdefteri.app.paper.export.AndroidPdfPageRenderer
import com.yanlisdefteri.app.paper.export.AssetFontSource
import com.yanlisdefteri.app.paper.export.CachedPaperPdfMaker
import com.yanlisdefteri.core.qr.QrPayload
import com.yanlisdefteri.core.qr.QrScan
import com.yanlisdefteri.core.sheet.RectMm
import com.yanlisdefteri.core.sheet.SheetItem
import com.yanlisdefteri.core.sheet.SheetLayoutEngine
import com.yanlisdefteri.core.sheet.SheetMetrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.roundToInt

/** Gerçek PdfRenderer ile: üretilen PDF çizilir ve basılan her karekod okunur. */
@RunWith(AndroidJUnit4::class)
class PaperRenderingTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val renderer = AndroidPdfPageRenderer(Dispatchers.IO)

    private fun decode(
        page: Bitmap,
        area: RectMm,
    ): QrScan {
        val scale = page.width / SheetMetrics.PAGE_WIDTH_MM
        val width = (area.width * scale).roundToInt()
        val height = (area.height * scale).roundToInt()
        val pixels = IntArray(width * height)
        page.getPixels(pixels, 0, width, (area.x * scale).roundToInt(), (area.y * scale).roundToInt(), width, height)
        val image = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(width, height, pixels)))
        val result = QRCodeReader().decode(image, mapOf(DecodeHintType.TRY_HARDER to true))
        return QrPayload.decode(result.text)
    }

    @Test
    fun everyPrintedQrCodeDecodesToItsQuestion() =
        runBlocking {
            val directory = File(context.cacheDir, "rendering-test").apply { mkdirs() }
            val images =
                (0 until 8).map {
                    PaperFixtures.questionImage(File(directory, "$it.png"), seed = it, colored = it % 3 == 0)
                }
            val request = PaperFixtures.request(images)
            val maker = CachedPaperPdfMaker(context.cacheDir, Dispatchers.IO, AssetFontSource(context.assets))

            val pdf = maker.make(request)

            val plan = SheetLayoutEngine.layout(request.sheetQuestions(), request.sheetOptions())
            plan.pages.forEachIndexed { index, page ->
                val bitmap = renderer.render(pdf.file, index, 2480)
                assertEquals(2480 to 3508, bitmap.width to bitmap.height)
                page.items.filterIsInstance<SheetItem.Qr>().forEach {
                    assertEquals(QrScan.Question(it.questionId), decode(bitmap, it.rect))
                }
                bitmap.recycle()
            }
        }

    @Test
    fun rendersOnWhiteAtPreviewWidth() =
        runBlocking {
            val directory = File(context.cacheDir, "preview-test").apply { mkdirs() }
            val image = PaperFixtures.questionImage(File(directory, "q.png"), seed = 1, colored = false)
            val maker = CachedPaperPdfMaker(directory, Dispatchers.IO, AssetFontSource(context.assets))
            val pdf = maker.make(PaperFixtures.request(listOf(image)))
            val copy = File(directory, "page.png")

            val page = renderer.render(pdf.file, 0, 600)
            copy.outputStream().use { page.compress(Bitmap.CompressFormat.PNG, 100, it) }

            assertEquals(-1, page.getPixel(2, 2))
            assertTrue(BitmapFactory.decodeFile(copy.path).width == 600)
        }
}
