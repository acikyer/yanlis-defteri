package com.yanlisdefteri.app.pdf

import android.graphics.Bitmap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

private const val QUALITY = 95
private const val FOLDER = "pdf-import"

class PdfExport(
    val images: List<File>,
    private val directory: File,
) {
    fun delete() {
        directory.deleteRecursively()
    }
}

class PdfPageExporter(
    private val cacheDir: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /** Sayfaları sayfa sırasıyla JPEG yazar; yarıda kalırsa hiçbir dosya bırakmaz. */
    suspend fun export(
        pdf: PdfFile,
        pages: List<Int>,
        onProgress: (Int) -> Unit,
    ): PdfExport {
        val directory = File(cacheDir, "$FOLDER/${UUID.randomUUID()}")
        var finished = false
        try {
            withContext(io) {
                if (!directory.mkdirs()) throw IOException("Klasör açılamadı: $directory")
            }
            val images =
                pages.sorted().mapIndexed { done, page ->
                    onProgress(done + 1)
                    write(pdf, page, File(directory, "page-${page + 1}.jpg"))
                }
            finished = true
            return PdfExport(images, directory)
        } finally {
            if (!finished) withContext(NonCancellable + io) { directory.deleteRecursively() }
        }
    }

    private suspend fun write(
        pdf: PdfFile,
        page: Int,
        target: File,
    ): File {
        val bitmap = pdf.printImage(page)
        try {
            withContext(io) {
                target.outputStream().use {
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, QUALITY, it)) throw IOException("JPEG yazılamadı")
                }
            }
        } finally {
            bitmap.recycle()
        }
        return target
    }
}
