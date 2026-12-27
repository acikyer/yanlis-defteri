package com.yanlisdefteri.app.pdf

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class RendererPdfReaderTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val reader = RendererPdfReader(context)
    private val colors = listOf(Color.RED, Color.GREEN, Color.BLUE)

    // Her sayfanın yalnız sol üst köşesi boyalıdır; gerisi saydam kalır.
    private fun threePages(): File =
        File(context.cacheDir, "uc-sayfa.pdf").also { file ->
            val document = PdfDocument()
            val sizes = listOf(595 to 842, 360 to 180, 1684 to 2382)
            sizes.forEachIndexed { index, (width, height) ->
                val page = document.startPage(PdfDocument.PageInfo.Builder(width, height, index + 1).create())
                val paint = Paint().apply { color = colors[index] }
                page.canvas.drawRect(0f, 0f, width / 2f, height / 2f, paint)
                document.finishPage(page)
            }
            file.outputStream().use { document.writeTo(it) }
            document.close()
        }

    private fun problemOf(uri: Uri): PdfProblem? =
        runBlocking {
            try {
                reader.open(uri).close()
                null
            } catch (error: PdfOpenException) {
                error.problem
            }
        }

    @Test
    fun rendersPagesInOrderAtPrintSizeOnWhite() =
        runBlocking {
            val pdf = reader.open(Uri.fromFile(threePages()))

            assertEquals("uc-sayfa.pdf" to 3, pdf.name to pdf.pageCount)
            val sizes = listOf(2480 to 3508, 1500 to 750, 2896 to 4096)
            sizes.forEachIndexed { index, size ->
                val bitmap = pdf.printImage(index)
                assertEquals(size, bitmap.width to bitmap.height)
                assertEquals(colors[index], bitmap.getPixel(bitmap.width / 4, bitmap.height / 4))
                assertEquals(Color.WHITE, bitmap.getPixel(bitmap.width - 10, bitmap.height - 10))
                bitmap.recycle()
            }
            val preview = pdf.preview(1, 200)
            assertEquals(200 to 100, preview.width to preview.height)
            pdf.close()
            pdf.close()
        }

    @Test
    fun brokenEmptyAndMissingFilesAreToldApart() {
        val broken = File(context.cacheDir, "bozuk.pdf").apply { writeText("pdf değil") }
        val empty = File(context.cacheDir, "bos.pdf").apply { writeBytes(ByteArray(0)) }

        assertEquals(PdfProblem.CORRUPT, problemOf(Uri.fromFile(broken)))
        assertEquals(PdfProblem.EMPTY, problemOf(Uri.fromFile(empty)))
        assertEquals(PdfProblem.MISSING, problemOf(Uri.fromFile(File(context.cacheDir, "yok.pdf"))))
    }
}
