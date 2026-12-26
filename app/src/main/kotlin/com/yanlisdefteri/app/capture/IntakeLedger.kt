package com.yanlisdefteri.app.capture

import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

private const val TAG = "IntakeLedger"

// Anahtar yalnız bekleyen dosya silinene dek gerekir; bu sayı aynı anda bekleyebilecek çekimin çok üstünde.
private const val CAPACITY = 200

private val LINE = Regex("""([0-9A-Za-z-]{1,64})\t(\d{1,9})\t([0-9A-Za-z-]+(?:,[0-9A-Za-z-]+)*)""")

/** Sıraya girmiş isteklerin kalıcı kaydı; engelleyicidir ve eşzamanlı çağrılmamalıdır. */
internal class IntakeLedger(
    private val file: File,
    private val capacity: Int = CAPACITY,
) {
    fun find(key: String): IntakeSummary? = read().lastOrNull { it.first == key }?.second

    fun put(
        key: String,
        summary: IntakeSummary,
    ) {
        val entries = (read().filter { it.first != key } + (key to summary)).takeLast(capacity)
        val text =
            entries.joinToString("") { (id, saved) ->
                "$id\t${saved.unreadableCount}\t${saved.photoIds.joinToString(",")}\n"
            }
        write(text)
    }

    private fun read(): List<Pair<String, IntakeSummary>> {
        if (!file.exists()) return emptyList()
        return file.readLines().mapNotNull(::parse)
    }

    private fun parse(line: String): Pair<String, IntakeSummary>? {
        val match = LINE.matchEntire(line)
        if (match == null) {
            Log.w(TAG, "Bozuk kayıt satırı atlandı")
            return null
        }
        val (key, unreadable, ids) = match.destructured
        return key to IntakeSummary(ids.split(','), unreadable.toInt())
    }

    // Yarım yazılan dosya eski kaydın yerini almasın.
    private fun write(text: String) {
        val directory = file.absoluteFile.parentFile
        if (directory != null && !directory.isDirectory && !directory.mkdirs()) throw IOException("Klasör oluşturulamadı.")
        val temporary = File(directory, "${file.name}.tmp")
        FileOutputStream(temporary).use {
            it.write(text.toByteArray())
            it.fd.sync()
        }
        Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE)
    }
}
