package com.yanlisdefteri.app.processing.intake

import android.content.ContentResolver
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.logging.Level
import java.util.logging.Logger

private const val PARTIAL_SUFFIX = ".part"

/** Tek görseli akışla dosyaya kopyalar. */
internal class ImageCopier(
    private val resolver: ContentResolver,
) {
    private val logger = Logger.getLogger(ImageCopier::class.java.name)

    /** Açılamayan ya da görsel olmayan girdide null döner. */
    suspend fun copy(
        image: Uri,
        target: File,
    ): File? {
        val partial = File(target.path + PARTIAL_SUFFIX)
        return try {
            if (writeTo(image, partial) && isImage(partial)) {
                if (!partial.renameTo(target)) throw IOException("Geçici dosya yeniden adlandırılamadı")
                target
            } else {
                logger.warning("Görsel açılamadı ya da görsel değil")
                null
            }
        } catch (e: IOException) {
            logger.log(Level.WARNING, "Görsel kopyalanamadı", e)
            null
        } catch (e: SecurityException) {
            logger.log(Level.WARNING, "Görsele erişim izni yok", e)
            null
        } finally {
            // Başarılı kopyada geçici dosya yeniden adlandırıldığı için zaten yoktur.
            if (partial.exists() && !partial.delete()) logger.warning("Geçici dosya silinemedi: ${partial.name}")
        }
    }

    private suspend fun writeTo(
        image: Uri,
        file: File,
    ): Boolean {
        val source = resolver.openInputStream(image) ?: return false
        source.use { input -> file.outputStream().use { output -> copyCancellably(input, output) } }
        return true
    }

    private suspend fun copyCancellably(
        input: InputStream,
        output: OutputStream,
    ) {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            currentCoroutineContext().ensureActive()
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
