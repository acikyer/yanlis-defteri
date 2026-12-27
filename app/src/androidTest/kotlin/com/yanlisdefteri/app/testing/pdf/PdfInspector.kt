package com.yanlisdefteri.app.testing.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File

data class PageSize(
    val width: Int,
    val height: Int,
)

/** Üretilen PDF'i açıp sayfa sayısını, boyutunu ve karekodlarını okur. */
class PdfInspector private constructor(
    descriptor: ParcelFileDescriptor,
) : AutoCloseable {
    private val renderer = PdfRenderer(descriptor)

    constructor(file: File) : this(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY))

    constructor(context: Context, uri: Uri) : this(
        requireNotNull(context.contentResolver.openFileDescriptor(uri, "r")) { "PDF açılamadı: $uri" },
    )

    val pageCount: Int get() = renderer.pageCount

    /** Punto cinsinden; A4 595x842'dir. */
    fun pageSize(index: Int): PageSize = renderer.openPage(index).use { PageSize(it.width, it.height) }

    fun render(
        index: Int,
        scale: Int = SCALE,
    ): Bitmap =
        renderer.openPage(index).use { page ->
            val bitmap = Bitmap.createBitmap(page.width * scale, page.height * scale, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
            bitmap
        }

    fun qrCodes(index: Int): List<String> = QrDecoder.decode(render(index))

    override fun close() = renderer.close()

    private companion object {
        const val SCALE = 3
    }
}
