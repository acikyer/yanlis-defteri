package com.yanlisdefteri.app.exam

import android.util.AtomicFile
import android.util.Log
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

private const val FILE_NAME = "exam-session.json"
private const val TAG = "ExamStore"

/** Uygulamada tek örnek olmalı: yazma sırasını kendi kilidi korur. */
class ExamStore(
    directory: File,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val file = AtomicFile(File(directory, FILE_NAME))
    private val mutex = Mutex()

    /** Kayıt yoksa ya da bozuksa null döner; bozuk dosya silinir. */
    suspend fun load(): ExamSession? =
        locked {
            val session = read()
            if (session != null && !session.isValid) discard("geçersiz alan")
            session?.takeIf { it.isValid }
        }

    suspend fun save(session: ExamSession) =
        locked {
            val stream = file.startWrite()
            var written = false
            try {
                stream.write(Json.encodeToString(session).toByteArray())
                file.finishWrite(stream)
                written = true
            } finally {
                if (!written) file.failWrite(stream)
            }
            // finishWrite yeniden adlandırma hatasını yalnız log'a yazar; burada görünür olmalı.
            if (read() != session) throw IOException("Deneme kaydı yazılamadı")
        }

    suspend fun clear() =
        locked {
            file.delete()
            if (file.baseFile.exists() || sibling(".bak").exists()) throw IOException("Deneme kaydı silinemedi")
        }

    // Android 10 ve altında AtomicFile yedeği ".bak" adıyla tutar.
    private fun sibling(suffix: String) = File(file.baseFile.path + suffix)

    private fun read(): ExamSession? {
        if (!file.baseFile.exists() && !sibling(".new").exists() && !sibling(".bak").exists()) return null
        return try {
            Json.decodeFromString<ExamSession>(file.readFully().decodeToString())
        } catch (error: java.io.FileNotFoundException) {
            // Yalnız yarıda kalan ilk yazmada asıl dosya yoktur; varken açılamaması hatadır.
            if (file.baseFile.exists()) throw error
            Log.w(TAG, "Deneme kaydı tamamlanmamış", error)
            null
        } catch (error: SerializationException) {
            discard(error.javaClass.simpleName)
            null
        } catch (error: IllegalArgumentException) {
            discard(error.javaClass.simpleName)
            null
        }
    }

    private fun discard(reason: String) {
        Log.w(TAG, "Bozuk deneme kaydı siliniyor: $reason")
        file.delete()
    }

    private suspend fun <T> locked(block: () -> T): T = mutex.withLock { withContext(NonCancellable + dispatcher) { block() } }
}
