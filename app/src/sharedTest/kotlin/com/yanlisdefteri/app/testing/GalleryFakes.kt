package com.yanlisdefteri.app.testing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.core.net.toUri
import com.yanlisdefteri.app.capture.IntakeSummary
import com.yanlisdefteri.app.capture.PhotoIntake
import com.yanlisdefteri.app.gallery.MediaGallery
import com.yanlisdefteri.app.gallery.SharpnessCheck
import com.yanlisdefteri.app.pdf.PdfFile
import com.yanlisdefteri.app.pdf.PdfReader
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableSharedFlow
import java.io.File

/** Koyu masa üstünde yazılı kâğıt; gerçek kitap görseli yerine kodla çizilir. */
fun drawPaper(
    width: Int,
    height: Int,
    seed: Int,
    desk: Int = Color.rgb(125, 115, 105),
): Bitmap {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(desk)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = Color.rgb(222, 220, 214)
    val margin = width / 12f
    canvas.drawRect(margin, margin, width - margin, height - margin, paint)
    paint.color = Color.rgb(30, 30, 30)
    paint.textSize = width / 14f
    repeat(LINES) { line ->
        val y = margin + paint.textSize * (line + 2) * LINE_SPACING
        if (y < height - margin) canvas.drawText("Soru ${seed + line}: 2x + 5 = 13", margin * 1.5f, y, paint)
    }
    return bitmap
}

private const val LINES = 9
private const val LINE_SPACING = 1.3f

fun fakeUri(id: Long): Uri = "content://test/photo/$id".toUri()

class FakeGallery(
    var ids: List<Long> = emptyList(),
    var failure: Exception? = null,
) : MediaGallery {
    val changed = MutableSharedFlow<Unit>(extraBufferCapacity = 8)

    override suspend fun photoIds(): List<Long> {
        failure?.let { throw it }
        return ids
    }

    override fun uriFor(id: Long): Uri = fakeUri(id)

    override fun changes() = changed

    override suspend fun thumbnail(
        uri: Uri,
        sizePx: Int,
    ): Bitmap = drawPaper(120, 154, uri.lastPathSegment?.toIntOrNull() ?: 0)
}

/** [hold] açıkken her ölçüm [release] çağrılana kadar bekler. */
class FakeSharpness(
    var hold: Boolean = false,
) : SharpnessCheck {
    val blurry = mutableSetOf<Uri>()
    val unreadable = mutableSetOf<Uri>()
    val started = mutableListOf<Uri>()
    val cancelled = mutableListOf<Uri>()
    private val gates = mutableMapOf<Uri, CompletableDeferred<Unit>>()
    var running = 0
    var peak = 0

    override suspend fun isBlurry(uri: Uri): Boolean? {
        started += uri
        running++
        peak = maxOf(peak, running)
        var done = false
        try {
            if (hold) gates.getOrPut(uri) { CompletableDeferred() }.await()
            done = true
        } finally {
            running--
            if (!done) cancelled += uri
        }
        return if (uri in unreadable) null else uri in blurry
    }

    fun release(uri: Uri) {
        gates.getOrPut(uri) { CompletableDeferred() }.complete(Unit)
    }
}

class FakeIntake : PhotoIntake {
    val calls = mutableListOf<List<Uri>>()

    /** Çağrı anında dosyaların var olup olmadığı. */
    val existed = mutableListOf<Boolean>()
    var gate: CompletableDeferred<Unit>? = null
    var failure: Exception? = null
    var unreadable = 0

    override suspend fun add(
        images: List<Uri>,
        subject: Subject?,
        replacesPhotoId: Long?,
    ): IntakeSummary {
        calls += images
        existed += images.filter { it.scheme == "file" }.map { File(requireNotNull(it.path)).length() > 0 }
        gate?.await()
        failure?.let { throw it }
        return IntakeSummary(List((images.size - unreadable).coerceAtLeast(0)) { it + 1L }, unreadable)
    }
}

class FakePdfFile(
    override val pageCount: Int,
    override val name: String = "deneme-3.pdf",
) : PdfFile {
    val printed = mutableListOf<Int>()
    var previewFailure: Exception? = null
    var printFailure: Exception? = null
    var printGate: CompletableDeferred<Unit>? = null
    var closed = false

    override suspend fun preview(
        page: Int,
        widthPx: Int,
    ): Bitmap {
        previewFailure?.let { throw it }
        return drawPaper(240, 340, page, desk = Color.WHITE)
    }

    override suspend fun printImage(page: Int): Bitmap {
        printGate?.await()
        printFailure?.let { throw it }
        printed += page
        return drawPaper(60, 84, page)
    }

    override suspend fun close() {
        closed = true
    }
}

class FakePdfReader(
    var file: FakePdfFile = FakePdfFile(12),
    var failure: Exception? = null,
) : PdfReader {
    override suspend fun open(uri: Uri): PdfFile {
        failure?.let { throw it }
        return file
    }
}
