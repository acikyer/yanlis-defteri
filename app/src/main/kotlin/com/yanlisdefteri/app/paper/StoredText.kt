package com.yanlisdefteri.app.paper

import android.util.AtomicFile
import android.util.Log
import java.io.File
import java.io.IOException

private const val TAG = "PaperStorage"

/** Yarım yazmaya karşı korunan küçük metin dosyası. */
internal class StoredText(
    private val file: File,
) {
    private val atomic = AtomicFile(file)

    var readFailed = false
        private set

    fun read(): String? {
        // Eski Android sürümlerinde yarım kalan yazmanın yedeği ".bak" adıyla durur.
        if (!file.exists() && !File("${file.path}.bak").exists()) return null
        return try {
            atomic.readFully().decodeToString()
        } catch (e: IOException) {
            Log.w(TAG, "Dosya okunamadı: ${file.name}", e)
            readFailed = true
            keepCopy()
            null
        }
    }

    fun write(text: String) {
        file.parentFile?.mkdirs()
        val stream = atomic.startWrite()
        try {
            stream.write(text.encodeToByteArray())
            atomic.finishWrite(stream)
        } catch (e: IOException) {
            atomic.failWrite(stream)
            throw e
        }
    }

    /** Bozuk içerik, üzerine yazılmadan önce kurtarılabilsin diye saklanır. */
    fun keepCopy() {
        if (!file.isFile) return
        try {
            file.copyTo(File("${file.path}.corrupt"), overwrite = true)
        } catch (e: IOException) {
            Log.w(TAG, "Bozuk dosyanın kopyası alınamadı: ${file.name}", e)
        }
    }
}
