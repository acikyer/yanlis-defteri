package com.yanlisdefteri.app.report

import android.content.Context
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream
import java.time.LocalDate

/** A4, punto cinsinden. */
internal const val PAGE_WIDTH = 595
internal const val PAGE_HEIGHT = 842

fun renderReportPdf(
    context: Context,
    report: WeeklyReport,
    today: LocalDate,
): ByteArray {
    val document = PdfDocument()
    try {
        val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
        ReportPage(context, report, weeksAgo(report.weekStart, today)).draw(page.canvas)
        document.finishPage(page)
        return ByteArrayOutputStream().also(document::writeTo).toByteArray()
    } finally {
        document.close()
    }
}
