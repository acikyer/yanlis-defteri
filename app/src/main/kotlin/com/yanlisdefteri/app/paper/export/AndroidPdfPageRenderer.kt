package com.yanlisdefteri.app.paper.export

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.core.graphics.createBitmap
import com.yanlisdefteri.app.paper.PdfPageRenderer
import com.yanlisdefteri.core.sheet.SheetMetrics
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

internal const val PRINT_WIDTH_PX = 2480

class AndroidPdfPageRenderer(
    private val dispatcher: CoroutineDispatcher,
) : PdfPageRenderer {
    // PdfRenderer süreç genelinde aynı anda tek sayfa açılmasını ister.
    private val mutex = Mutex()

    override suspend fun render(
        file: File,
        pageIndex: Int,
        widthPx: Int,
    ): Bitmap =
        mutex.withLock {
            withContext(dispatcher) { memoryAsIo("Bellek yetmedi, sayfa çizilemedi") { draw(file, pageIndex, widthPx) } }
        }

    private fun draw(
        file: File,
        pageIndex: Int,
        widthPx: Int,
    ): Bitmap =
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                renderer.openPage(pageIndex).use { drawPage(it, widthPx) }
            }
        }

    private fun drawPage(
        page: PdfRenderer.Page,
        widthPx: Int,
    ): Bitmap {
        val height = (widthPx * SheetMetrics.PAGE_HEIGHT_MM / SheetMetrics.PAGE_WIDTH_MM).roundToInt()
        val bitmap = createBitmap(widthPx, height)
        bitmap.eraseColor(Color.WHITE)
        val mode =
            if (widthPx >= PRINT_WIDTH_PX) PdfRenderer.Page.RENDER_MODE_FOR_PRINT else PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
        page.render(bitmap, null, null, mode)
        return bitmap
    }
}
