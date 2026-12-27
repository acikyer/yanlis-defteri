package com.yanlisdefteri.app.testing.samples

import android.graphics.pdf.PdfDocument
import java.io.File

/** Her sayfasında bir uydurma soru olan A4 PDF. */
object SamplePdf {
    const val PAGE_WIDTH = 595
    const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f

    fun write(file: File): File {
        val document = PdfDocument()
        SampleQuestions.all.forEachIndexed { index, question ->
            val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, index + 1).create())
            question.draw(page.canvas, MARGIN, MARGIN, PAGE_WIDTH - 2 * MARGIN)
            document.finishPage(page)
        }
        file.outputStream().use(document::writeTo)
        document.close()
        return file
    }
}
