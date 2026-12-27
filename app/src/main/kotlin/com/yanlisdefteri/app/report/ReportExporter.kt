package com.yanlisdefteri.app.report

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import com.yanlisdefteri.app.documents.DocumentTarget
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.LocalDate

private const val TAG = "ReportExporter"
private const val SHARED_DIRECTORY = "shared/report"
private const val PDF_TYPE = "application/pdf"

fun reportFileName(report: WeeklyReport): String = "haftalik-karne-${report.weekStart}.pdf"

interface ReportExporter {
    /** [target] dolu olabilir: yazmadan önceki hatada yalnız boşsa silinir. Belge adını ya da null döndürür. */
    suspend fun save(
        target: Uri,
        today: LocalDate,
        report: suspend () -> WeeklyReport,
    ): String?

    suspend fun shareIntent(
        report: WeeklyReport,
        today: LocalDate,
    ): Intent
}

class PdfReportExporter(
    context: Context,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val render: (Context, WeeklyReport, LocalDate) -> ByteArray = ::renderReportPdf,
) : ReportExporter {
    private val context = context.applicationContext

    override suspend fun save(
        target: Uri,
        today: LocalDate,
        report: suspend () -> WeeklyReport,
    ): String? =
        withContext(dispatcher) {
            val document = DocumentTarget(context, target)
            val wasEmpty = document.isEmpty()
            var writing = false
            var written = false
            try {
                val bytes = render(context, report(), today)
                ensureActive()
                val stream = document.openForWrite()
                writing = true
                stream.use { it.write(bytes) }
                written = true
            } finally {
                if (!written && (writing || wasEmpty)) document.delete()
            }
            document.name()
        }

    override suspend fun shareIntent(
        report: WeeklyReport,
        today: LocalDate,
    ): Intent =
        withContext(dispatcher) {
            val file = writeShared(reportFileName(report), render(context, report, today))
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            val send =
                Intent(Intent.ACTION_SEND)
                    .setType(PDF_TYPE)
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            send.clipData = ClipData.newRawUri(file.name, uri)
            Intent.createChooser(send, null).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

    private fun writeShared(
        name: String,
        bytes: ByteArray,
    ): File {
        val directory = File(context.cacheDir, SHARED_DIRECTORY)
        if (!directory.mkdirs() && !directory.isDirectory) throw IOException("Paylaşım klasörü açılamadı")
        val partial = File(directory, "$name.part")
        val file = File(directory, name)
        try {
            partial.writeBytes(bytes)
            if (!partial.renameTo(file)) throw IOException("PDF dosyası oluşturulamadı")
        } finally {
            if (partial.exists() && !partial.delete()) Log.w(TAG, "Geçici dosya silinemedi")
        }
        return file
    }
}
