package com.yanlisdefteri.data.files

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

enum class StoreFolder(
    val directory: String,
) {
    ORIGINALS("originals"),
    QUESTIONS("questions"),
    THUMBS("thumbs"),
    SOLUTIONS("solutions"),
    LOGO("logo"),
    CURRICULUM("curriculum"),
}

class InsufficientSpaceException(
    val neededBytes: Long,
) : IOException("Telefonda yeterli boş yer yok.")

/** Veritabanında "klasör/ad" biçiminde göreli yol tutulur. İşlevler engelleyicidir; IO iş parçacığında çağrılır. */
class FileStore(
    private val root: File,
    private val cacheRoot: File,
    private val usableSpace: (File) -> Long = { it.usableSpace },
) {
    /** A4 çıktıları; sistem yer açmak için silebilir, yedeğe girmez. */
    val sheetsCache: File
        get() = File(cacheRoot, "sheets").apply { ensureDirectory(this) }

    fun file(path: String): File {
        require(isStorePath(path)) { "Geçersiz dosya yolu." }
        return File(root, path)
    }

    fun requireFreeSpace(bytes: Long = 0) {
        ensureDirectory(root)
        val needed = bytes + RESERVE_BYTES
        if (usableSpace(root) < needed) throw InsufficientSpaceException(needed)
    }

    /** Yarım dosya görünmesin diye önce geçici ada yazılır, sonra yeniden adlandırılır. */
    fun write(
        folder: StoreFolder,
        extension: String,
        block: (OutputStream) -> Unit,
    ): String {
        requireFreeSpace()
        val path = newPath(folder.directory, extension)
        val target = file(path)
        val directory = File(root, folder.directory)
        ensureDirectory(directory)
        val temporary = File(directory, ".tmp-${UUID.randomUUID()}")
        try {
            FileOutputStream(temporary).use {
                block(it)
                it.fd.sync()
            }
            move(temporary, target)
        } finally {
            if (temporary.exists()) deleteFile(temporary)
        }
        return path
    }

    fun newPath(
        directory: String,
        extension: String,
    ): String {
        val suffix = extension.lowercase(java.util.Locale.ROOT).filter { it in 'a'..'z' || it in '0'..'9' }.take(MAX_EXTENSION)
        val name = UUID.randomUUID().toString()
        return if (suffix.isEmpty()) "$directory/$name" else "$directory/$name.$suffix"
    }

    fun adopt(
        source: File,
        path: String,
    ) {
        val target = file(path)
        target.parentFile?.let(::ensureDirectory)
        move(source, target)
    }

    fun delete(paths: Collection<String>) {
        paths.forEach { path ->
            val file = file(path)
            if (file.exists()) deleteFile(file)
        }
    }

    /** Yeni yazılıp henüz kayda geçmemiş dosyalar silinmesin diye yalnız [olderThan] öncesi temizlenir. */
    fun removeOrphans(
        referenced: Set<String>,
        olderThan: Long,
    ): Int {
        var removed = 0
        for (folder in StoreFolder.entries) {
            File(root, folder.directory).listFiles().orEmpty().forEach { file ->
                val orphan = "${folder.directory}/${file.name}" !in referenced && file.lastModified() < olderThan
                if (orphan && file.isFile) {
                    deleteFile(file)
                    removed++
                }
            }
        }
        return removed
    }

    internal val restoreJournal: File
        get() = File(root, "restore-journal.json")

    internal val corruptRestoreJournal: File
        get() = File(root, "restore-journal.corrupt.json")

    internal fun writeRestoreJournal(text: String) {
        ensureDirectory(root)
        val temporary = File(root, "${restoreJournal.name}.tmp")
        FileOutputStream(temporary).use {
            it.write(text.toByteArray())
            it.fd.sync()
        }
        move(temporary, restoreJournal)
    }

    fun newStagingDirectory(): File = File(root, "staging/${UUID.randomUUID()}").apply { ensureDirectory(this) }

    /** Yarıda kalmış geri yüklemelerin artıkları. */
    fun clearStaging() {
        File(root, "staging").deleteRecursively()
    }

    companion object {
        private const val RESERVE_BYTES = 10L * 1024 * 1024
        private const val MAX_EXTENSION = 10
        private val storePath =
            Regex("(${StoreFolder.entries.joinToString("|") { it.directory }})/[A-Za-z0-9_-][A-Za-z0-9._-]{0,127}")

        fun isStorePath(path: String): Boolean = storePath.matches(path)
    }
}

private fun ensureDirectory(directory: File) {
    // Önce mkdirs: klasörü aynı anda başkası açarsa false döner, sonra bakmak bunu hata saymaz.
    if (!directory.mkdirs() && !directory.isDirectory) throw IOException("Klasör oluşturulamadı.")
}

private fun move(
    source: File,
    target: File,
) {
    Files.move(source.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE)
}

private fun deleteFile(file: File) {
    Files.deleteIfExists(file.toPath())
}
