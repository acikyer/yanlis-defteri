package com.yanlisdefteri.app.documents

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Log
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.io.OutputStream

private const val TAG = "DocumentTarget"

/** Kullanıcının dosya seçicide gösterdiği hedef belge. */
internal class DocumentTarget(
    private val context: Context,
    private val uri: Uri,
) {
    fun isEmpty(): Boolean = column(OpenableColumns.SIZE) { getLong(it) } == 0L

    fun name(): String? = column(OpenableColumns.DISPLAY_NAME) { getString(it) }

    fun openForWrite(): OutputStream = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Belge açılamadı")

    // Silme başarısız olsa da asıl yazma hatası çağırana ulaşmalı.
    @Suppress("TooGenericExceptionCaught")
    fun delete() {
        try {
            if (DocumentsContract.isDocumentUri(context, uri)) {
                DocumentsContract.deleteDocument(context.contentResolver, uri)
            } else {
                context.contentResolver.delete(uri, null, null)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Yarım kalan belge silinemedi", error)
        }
    }

    // Sağlayıcı sorguyu her türlü hatayla reddedebilir; bu, kaydı başarısız yapmaz.
    @Suppress("TooGenericExceptionCaught")
    private fun <T> column(
        name: String,
        read: Cursor.(Int) -> T,
    ): T? =
        try {
            context.contentResolver.query(uri, arrayOf(name), null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(name)
                if (index >= 0 && cursor.moveToFirst() && !cursor.isNull(index)) cursor.read(index) else null
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Belge bilgisi okunamadı", error)
            null
        }
}
