package com.yanlisdefteri.app.testing.samples

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import java.io.File

/** Örnek dosyaları MediaStore'a yazar; dönen adres paylaşım niyetinde kullanılabilir. */
@RequiresApi(Build.VERSION_CODES.Q)
class SampleFiles(
    private val context: Context,
) : AutoCloseable {
    private val created = mutableListOf<Uri>()

    fun image(page: SamplePage): Uri {
        val file = SampleImages.write(page, File(context.cacheDir, "${page.name.lowercase(java.util.Locale.ROOT)}.jpg"))
        return publish(file, "image/jpeg", MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "Pictures/yanlis-test")
    }

    fun pdf(): Uri {
        val file = SamplePdf.write(File(context.cacheDir, "ornek.pdf"))
        return publish(file, "application/pdf", MediaStore.Downloads.EXTERNAL_CONTENT_URI, "Download/yanlis-test")
    }

    /** Başka uygulamadan "Paylaş" ile gelmiş gibi. */
    fun shareIntent(uris: List<Uri>): Intent {
        require(uris.isNotEmpty()) { "Paylaşılacak dosya yok" }
        val intent = Intent(if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE)
        intent.type = context.contentResolver.getType(uris.first())
        if (uris.size == 1) {
            intent.putExtra(Intent.EXTRA_STREAM, uris.first())
        } else {
            intent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        }
        return intent.setPackage(context.packageName).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    override fun close() {
        created.forEach { context.contentResolver.delete(it, null, null) }
        created.clear()
    }

    private fun publish(
        file: File,
        mimeType: String,
        collection: Uri,
        folder: String,
    ): Uri {
        val values =
            ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
            }
        val resolver = context.contentResolver
        val uri = checkNotNull(resolver.insert(collection, values)) { "MediaStore kaydı açılamadı: ${file.name}" }
        created += uri
        checkNotNull(resolver.openOutputStream(uri)) { "MediaStore kaydı yazılamadı: $uri" }.use { output ->
            file.inputStream().use { it.copyTo(output) }
        }
        check(file.delete()) { "Geçici dosya silinemedi: $file" }
        return uri
    }
}
