package com.yanlisdefteri.data.backup

import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.coroutines.CoroutineContext

internal class BackupSource(
    val name: String,
    val size: Long,
    val open: () -> InputStream,
)

internal class ArchiveContent(
    val header: BackupHeader,
    val sources: List<BackupSource>,
    val missing: List<String>,
)

internal fun textSource(
    name: String,
    text: String,
): BackupSource {
    val bytes = text.toByteArray()
    return BackupSource(name, bytes.size.toLong()) { bytes.inputStream() }
}

internal fun fileSource(
    name: String,
    file: File,
): BackupSource = BackupSource(name, file.length()) { file.inputStream() }

internal fun InputStream.copyTracked(
    output: OutputStream,
    onBytes: (Int) -> Unit,
): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var read = read(buffer)
    while (read >= 0) {
        onBytes(read)
        digest.update(buffer, 0, read)
        output.write(buffer, 0, read)
        read = read(buffer)
    }
    return digest.digest().joinToString("") { "%02x".format(java.util.Locale.ROOT, it) }
}

/** Başlık ilk, döküm son giriştir. Akışı kapatmak çağıranın işidir. */
internal fun writeArchive(
    output: OutputStream,
    content: ArchiveContent,
    context: CoroutineContext,
    progress: BackupProgress,
) {
    val total = content.sources.sumOf { it.size }
    var done = 0L
    val zip = ZipOutputStream(output)
    // Görseller zaten sıkışık; hız için en hafif düzey.
    zip.setLevel(Deflater.BEST_SPEED)
    zip.writeText(BackupNames.HEADER, BackupNames.json.encodeToString(content.header))
    val entries =
        content.sources.map { source ->
            zip.putNextEntry(ZipEntry(source.name))
            var size = 0L
            val sha =
                source.open().use { input ->
                    input.copyTracked(zip) {
                        context.ensureActive()
                        size += it
                        done += it
                        progress.report(done, total)
                    }
                }
            zip.closeEntry()
            ManifestEntry(source.name, size, sha)
        }
    zip.writeText(BackupNames.MANIFEST, BackupNames.json.encodeToString(Manifest(entries, content.missing)))
    zip.finish()
    zip.flush()
}

private fun ZipOutputStream.writeText(
    name: String,
    text: String,
) {
    putNextEntry(ZipEntry(name))
    write(text.toByteArray())
    closeEntry()
}
