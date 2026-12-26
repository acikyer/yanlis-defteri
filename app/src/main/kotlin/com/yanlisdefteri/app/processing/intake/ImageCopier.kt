package com.yanlisdefteri.app.processing.intake

import android.content.ContentResolver
import android.graphics.BitmapFactory
import android.net.Uri
import android.webkit.MimeTypeMap
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.files.StoreFolder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.logging.Level
import java.util.logging.Logger
import kotlin.coroutines.CoroutineContext

/** Okuma tarafı hatası; yazma hatasından ayrılır. */
private class SourceException(
    cause: Exception,
) : IOException(cause)

// Görseli veren uygulamanın sağlayıcısı her türlü istisnayı fırlatabilir.
@Suppress("TooGenericExceptionCaught")
private fun <T> reading(block: () -> T): T =
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        throw SourceException(e)
    } catch (e: RuntimeException) {
        throw SourceException(e)
    }

private class SourceStream(
    source: InputStream,
) : FilterInputStream(source) {
    override fun read(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int = reading { super.read(buffer, offset, length) }

    override fun close() = reading { super.close() }
}

/** Tek görseli akışla dosya deposuna kopyalar. */
internal class ImageCopier(
    private val resolver: ContentResolver,
    private val files: FileStore,
) {
    private val logger = Logger.getLogger(ImageCopier::class.java.name)

    /** Depodaki yolu döner; okunamayan ya da görsel olmayan girdide null. Yazma hatasını fırlatır. */
    suspend fun copy(image: Uri): String? {
        val context = currentCoroutineContext()
        return try {
            val path = write(image, context)
            if (path != null && !isImage(files.file(path))) {
                files.delete(listOf(path))
                logger.warning("Girdi görsel değil")
                null
            } else {
                path
            }
        } catch (e: SourceException) {
            logger.log(Level.WARNING, "Görsel okunamadı", e)
            null
        }
    }

    private fun write(
        image: Uri,
        context: CoroutineContext,
    ): String? {
        val source = reading { resolver.openInputStream(image) }
        if (source == null) {
            logger.warning("Görsel açılamadı")
            return null
        }
        return SourceStream(source).use { input ->
            files.write(StoreFolder.ORIGINALS, extensionOf(image)) { copyCancellably(input, it, context) }
        }
    }

    private fun extensionOf(image: Uri): String =
        reading { resolver.getType(image) }?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }.orEmpty()

    private fun copyCancellably(
        input: InputStream,
        output: OutputStream,
        context: CoroutineContext,
    ) {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            context.ensureActive()
            val count = input.read(buffer)
            if (count < 0) return
            output.write(buffer, 0, count)
        }
    }

    private fun isImage(file: File): Boolean {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        return bounds.outWidth > 0 && bounds.outHeight > 0
    }
}
