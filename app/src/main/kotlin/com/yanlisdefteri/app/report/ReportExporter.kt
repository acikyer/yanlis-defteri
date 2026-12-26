package com.yanlisdefteri.app.report

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.LocalDate

private const val TAG = "ReportExporter"
private const val SHARED_DIRECTORY = "shared"
private const val PDF_TYPE = "application/pdf"

fun reportFileName(report: WeeklyReport): String = "haftalik-karne-${report.weekStart}.pdf"

interface ReportExporter {
    /** [target] kullanıcının seçtiği belgedir; karne okunamaz ya da yazılamazsa silinir ve hata fırlatılır. */
    suspend fun save(
        target: Uri,
        today: LocalDate,
        report: suspend () -> WeeklyReport,
    )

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
    ) = withContext(dispatcher) {
        var written = false
        try {
            val bytes = render(context, report(), today)
            val stream = context.contentResolver.openOutputStream(target, "wt") ?: throw IOException("Belge açılamadı")
            stream.use { it.write(bytes) }
            written = true
        } finally {
            if (!written) delete(target)
        }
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
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Paylaşım klasörü açılamadı")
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

    // Silme başarısız olsa da asıl yazma hatası çağırana ulaşmalı.
    private fun delete(target: Uri) {
        runCatching {
            if (DocumentsContract.isDocumentUri(context, target)) {
                DocumentsContract.deleteDocument(context.contentResolver, target)
            } else {
                context.contentResolver.delete(target, null, null)
            }
        }.onFailure { Log.w(TAG, "Yarım kalan belge silinemedi", it) }
    }
}
