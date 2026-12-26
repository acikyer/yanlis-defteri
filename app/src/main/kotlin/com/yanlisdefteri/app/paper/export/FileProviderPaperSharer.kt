package com.yanlisdefteri.app.paper.export

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.yanlisdefteri.app.paper.PaperPdf
import com.yanlisdefteri.app.paper.PaperSharer

private const val AUTHORITY_SUFFIX = ".files"
private val WHATSAPP_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")

class FileProviderPaperSharer(
    private val context: Context,
) : PaperSharer {
    override fun whatsAppIntent(pdf: PaperPdf): Intent {
        val installed =
            WHATSAPP_PACKAGES
                .map { send(pdf).setPackage(it) }
                .firstOrNull { it.resolveActivity(context.packageManager) != null }
        return installed ?: shareIntent(pdf)
    }

    override fun shareIntent(pdf: PaperPdf): Intent = Intent.createChooser(send(pdf), null)

    private fun send(pdf: PaperPdf): Intent {
        val authority = context.packageName + AUTHORITY_SUFFIX
        val uri = FileProvider.getUriForFile(context, authority, pdf.file, pdf.displayName)
        return Intent(Intent.ACTION_SEND).apply {
            type = SaveKind.PDF.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(pdf.displayName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
