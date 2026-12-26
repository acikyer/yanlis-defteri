package com.yanlisdefteri.app.paper.export

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.paper.PaperExporter
import com.yanlisdefteri.app.paper.PaperPdf
import com.yanlisdefteri.app.paper.PdfPageRenderer
import com.yanlisdefteri.app.paper.SaveResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.OutputStream

private const val PNG_QUALITY = 100
private const val TAG = "PaperExporter"

/** Android 8-9'da kaydetmeden önce WRITE_EXTERNAL_STORAGE izni istenmeli mi. */
fun needsStoragePermission(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
        context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED

class MediaStorePaperExporter(
    private val context: Context,
    private val renderer: PdfPageRenderer,
    private val dispatcher: CoroutineDispatcher,
) : PaperExporter {
    override suspend fun savePdf(pdf: PaperPdf): SaveResult =
        save(R.string.paper_saved_downloads, count = 1) { entries ->
            val entry = createEntry(context, SaveKind.PDF, pdf.displayName).also(entries::add)
            entry.write { output -> pdf.file.inputStream().use { it.copyTo(output) } }
        }

    override suspend fun saveImages(pdf: PaperPdf): SaveResult =
        save(R.string.paper_saved_gallery, pdf.pageCount) { entries ->
            val base = pdf.displayName.removeSuffix(PDF_EXTENSION)
            for (page in 0 until pdf.pageCount) {
                val bitmap = renderer.render(pdf.file, page, PRINT_WIDTH_PX)
                try {
                    val entry = createEntry(context, SaveKind.IMAGE, "$base ${page + 1}.png").also(entries::add)
                    entry.write { output ->
                        if (!bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, output)) {
                            throw IOException("Görsel yazılamadı")
                        }
                    }
                } finally {
                    bitmap.recycle()
                }
            }
        }

    private fun SavedEntry.write(content: (OutputStream) -> Unit) = open().use(content)

    /** Bütün dosyalar yazılmadan hiçbiri yayımlanmaz; hata ve iptalde hepsi silinir. */
    private suspend fun save(
        location: Int,
        count: Int,
        block: suspend (MutableList<SavedEntry>) -> Unit,
    ): SaveResult =
        withContext(dispatcher) {
            val entries = mutableListOf<SavedEntry>()
            var done = false
            try {
                block(entries)
                ensureActive()
                entries.forEach { it.publish() }
                done = true
                SaveResult.Saved(context.getString(location), count)
            } catch (error: IOException) {
                failed(error)
            } catch (error: SecurityException) {
                failed(error)
            } finally {
                if (!done) entries.forEach(::discard)
            }
        }

    // Silinemeyen bir kayıt diğerlerinin silinmesini ve asıl sonucu engellemesin.
    private fun discard(entry: SavedEntry) {
        try {
            entry.discard()
        } catch (error: IOException) {
            Log.w(TAG, "Yarım kayıt silinemedi", error)
        } catch (error: SecurityException) {
            Log.w(TAG, "Yarım kayıt silinemedi", error)
        }
    }

    private fun failed(error: Exception): SaveResult {
        Log.w(TAG, "Kâğıt kaydedilemedi", error)
        return SaveResult.Failed
    }
}
