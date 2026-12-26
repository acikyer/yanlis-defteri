package com.yanlisdefteri.app.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.math.roundToInt

class RendererPdfReader(
    context: Context,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : PdfReader {
    private val context = context.applicationContext

    override suspend fun open(uri: Uri): PdfFile {
        var opened: PdfFile? = null
        var delivered = false
        try {
            withContext(io) { opened = create(uri) }
            delivered = true
            return requireNotNull(opened)
        } finally {
            // Ekran açılırken kapanırsa sonuç teslim edilmez; dosya açık kalmasın.
            if (!delivered) withContext(NonCancellable) { opened?.close() }
        }
    }

    private fun create(uri: Uri): PdfFile {
        val source = descriptor(uri)
        var created = false
        try {
            return RendererPdfFile(displayName(uri), renderer(source.descriptor), source, io).also { created = true }
        } finally {
            if (!created) source.release()
        }
    }

    private fun renderer(descriptor: ParcelFileDescriptor): PdfRenderer {
        val renderer = if (descriptor.statSize == 0L) null else parse(descriptor)
        if (renderer != null && renderer.pageCount > 0) return renderer
        renderer?.close()
        throw PdfOpenException(PdfProblem.EMPTY)
    }

    private fun parse(descriptor: ParcelFileDescriptor): PdfRenderer =
        try {
            PdfRenderer(descriptor)
        } catch (error: SecurityException) {
            throw PdfOpenException(PdfProblem.ENCRYPTED, error)
        } catch (error: IOException) {
            throw PdfOpenException(PdfProblem.CORRUPT, error)
        }

    private fun descriptor(uri: Uri): Source =
        try {
            val direct = context.contentResolver.openFileDescriptor(uri, "r") ?: missing()
            if (isSeekable(direct)) {
                Source(direct, null)
            } else {
                direct.close()
                copyToCache(uri)
            }
        } catch (error: IOException) {
            throw PdfOpenException(PdfProblem.MISSING, error)
        } catch (error: SecurityException) {
            throw PdfOpenException(PdfProblem.MISSING, error)
        }

    private fun missing(): Nothing = throw PdfOpenException(PdfProblem.MISSING)

    private fun isSeekable(descriptor: ParcelFileDescriptor): Boolean =
        try {
            Os.lseek(descriptor.fileDescriptor, 0, OsConstants.SEEK_CUR)
            true
        } catch (_: ErrnoException) {
            false
        }

    // PdfRenderer yalnız konumlanabilen dosyayla çalışır; bulut sağlayıcıları boru verebilir.
    private fun copyToCache(uri: Uri): Source {
        val file = File.createTempFile("source", ".pdf", context.cacheDir)
        var copied = false
        try {
            val input = context.contentResolver.openInputStream(uri) ?: missing()
            input.use { from -> file.outputStream().use { from.copyTo(it) } }
            val source = Source(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY), file)
            copied = true
            return source
        } finally {
            if (!copied) file.delete()
        }
    }

    private fun displayName(uri: Uri): String {
        val queried =
            if (uri.scheme == "content") {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) it.getString(0) else null
                }
            } else {
                null
            }
        return queried ?: uri.lastPathSegment ?: "PDF"
    }

    private class Source(
        val descriptor: ParcelFileDescriptor,
        private val copy: File?,
    ) {
        fun release() {
            descriptor.close()
            copy?.delete()
        }
    }

    private class RendererPdfFile(
        override val name: String,
        private val renderer: PdfRenderer,
        private val source: Source,
        private val io: CoroutineDispatcher,
    ) : PdfFile {
        override val pageCount: Int = renderer.pageCount
        private val mutex = Mutex()
        private var closed = false

        override suspend fun preview(
            page: Int,
            widthPx: Int,
        ): Bitmap =
            render(page, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) { width, height ->
                PixelSize(widthPx, (widthPx.toDouble() * height / width).roundToInt().coerceAtLeast(1))
            }

        override suspend fun printImage(page: Int): Bitmap = render(page, PdfRenderer.Page.RENDER_MODE_FOR_PRINT, ::printSize)

        override suspend fun close() {
            mutex.withLock {
                if (closed) return
                closed = true
                renderer.close()
                source.release()
            }
        }

        private suspend fun render(
            index: Int,
            mode: Int,
            sizeFor: (Int, Int) -> PixelSize,
        ): Bitmap =
            withContext(io) {
                mutex.withLock {
                    check(!closed) { "PDF kapatıldı" }
                    renderer.openPage(index).use { page ->
                        val size = sizeFor(page.width, page.height)
                        val bitmap = createBitmap(size.width, size.height)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, mode)
                        bitmap
                    }
                }
            }
    }
}
