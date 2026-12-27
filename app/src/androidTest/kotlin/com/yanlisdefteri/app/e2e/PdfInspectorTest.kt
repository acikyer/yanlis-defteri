package com.yanlisdefteri.app.e2e

import android.graphics.pdf.PdfDocument
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.pdf.PageSize
import com.yanlisdefteri.app.testing.pdf.PdfInspector
import com.yanlisdefteri.app.testing.pdf.drawQr
import com.yanlisdefteri.app.testing.samples.SamplePdf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PdfInspectorTest {
    // Robolectric PdfDocument'ı desteklemediği için bu test yalnız cihazda koşar.
    @get:Rule
    val folder = TemporaryFolder()

    private fun qrPdf(): File {
        val file = folder.newFile("karekod.pdf")
        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        page.canvas.drawQr("soru:17", 60f, 60f)
        page.canvas.drawQr("soru:42", 360f, 500f)
        document.finishPage(page)
        file.outputStream().use(document::writeTo)
        document.close()
        return file
    }

    @Test
    fun readsPageSizeAndEveryQrCode() {
        PdfInspector(qrPdf()).use { pdf ->
            assertEquals(1, pdf.pageCount)
            assertEquals(PageSize(595, 842), pdf.pageSize(0))
            assertEquals(listOf("soru:17", "soru:42"), pdf.qrCodes(0).sorted())
        }
    }

    @Test
    fun samplePdfHasThreeA4PagesWithoutQrCode() {
        PdfInspector(SamplePdf.write(folder.newFile("ornek.pdf"))).use { pdf ->
            assertEquals(3, pdf.pageCount)
            assertEquals(List(3) { PageSize(595, 842) }, List(3) { pdf.pageSize(it) })
            assertEquals(emptyList<String>(), pdf.qrCodes(0))
        }
    }
}
