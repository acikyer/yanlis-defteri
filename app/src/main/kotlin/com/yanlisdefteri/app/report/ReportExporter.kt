package com.yanlisdefteri.app.report

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.LocalDate

private const val TAG = "ReportExporter"
private const val SHARED_DIRECTORY = "shared"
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
            val wasEmpty = column(target, OpenableColumns.SIZE) { getLong(it) } == 0L
            var writing = false
            var written = false
            try {
                val bytes = render(context, report(), today)
                ensureActive()
                val stream = context.contentResolver.openOutputStream(target, "wt") ?: throw IOException("Belge açılamadı")
                writing = true
                stream.use { it.write(bytes) }
                written = true
            } finally {
                if (!written && (writing || wasEmpty)) delete(target)
            }
            column(target, OpenableColumns.DISPLAY_NAME) { getString(it) }
        }

    // Sağlayıcı sorguyu her türlü hatayla reddedebilir; bu, kaydı başarısız yapmaz.
    @Suppress("TooGenericExceptionCaught")
    private fun <T> column(
        target: Uri,
        name: String,
        read: Cursor.(Int) -> T,
    ): T? =
        try {
            context.contentResolver.query(target, arrayOf(name), null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(name)
                if (index >= 0 && cursor.moveToFirst() && !cursor.isNull(index)) cursor.read(index) else null
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Belge bilgisi okunamadı", error)
            null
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
    @Suppress("TooGenericExceptionCaught")
    private fun delete(target: Uri) {
        try {
            if (DocumentsContract.isDocumentUri(context, target)) {
                DocumentsContract.deleteDocument(context.contentResolver, target)
            } else {
                context.contentResolver.delete(target, null, null)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Yarım kalan belge silinemedi", error)
        }
    }
}
