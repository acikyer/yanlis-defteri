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
import com.yanlisdefteri.app.scan.QuestionCode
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
        area: MmRect,
    ): Long? {
        val scale = page.width / A4_WIDTH_MM
        val width = (area.width * scale).roundToInt()
        val height = (area.height * scale).roundToInt()
        val pixels = IntArray(width * height)
        page.getPixels(pixels, 0, width, (area.left * scale).roundToInt(), (area.top * scale).roundToInt(), width, height)
        val image = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(width, height, pixels)))
        val result = QRCodeReader().decode(image, mapOf(DecodeHintType.TRY_HARDER to true))
        return QuestionCode.decode(result.text)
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
            val layout = PaperFixtures.twoColumns()
            val maker = CachedPaperPdfMaker(layout, context.cacheDir, Dispatchers.IO, AssetFontSource(context.assets))

            val pdf = maker.make(request)

            layout.layOut(request).forEachIndexed { index, page ->
                val bitmap = renderer.render(pdf.file, index, 2480)
                assertEquals(2480 to 3508, bitmap.width to bitmap.height)
                page.questions.forEach { placed ->
                    val expected = request.items[placed.index].question.id
                    assertEquals(expected, decode(bitmap, requireNotNull(placed.qrCode)))
                }
                bitmap.recycle()
            }
        }

    @Test
    fun rendersOnWhiteAtPreviewWidth() =
        runBlocking {
            val directory = File(context.cacheDir, "preview-test").apply { mkdirs() }
            val image = PaperFixtures.questionImage(File(directory, "q.png"), seed = 1, colored = false)
            val maker =
                CachedPaperPdfMaker(PaperFixtures.twoColumns(), directory, Dispatchers.IO, AssetFontSource(context.assets))
            val pdf = maker.make(PaperFixtures.request(listOf(image)))
            val copy = File(directory, "page.png")

            val page = renderer.render(pdf.file, 0, 600)
            copy.outputStream().use { page.compress(Bitmap.CompressFormat.PNG, 100, it) }

            assertEquals(-1, page.getPixel(2, 2))
            assertTrue(BitmapFactory.decodeFile(copy.path).width == 600)
        }
}
