package com.yanlisdefteri.app.processing.vision

import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.curriculum.CurriculumParser
import com.yanlisdefteri.data.files.FileStore
import com.yanlisdefteri.data.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.logging.Level
import java.util.logging.Logger

/** Kullanıcının yüklediği konu listesi, yoksa ya da okunamazsa uygulamayla gelen. */
class CurriculumSource(
    private val settings: SettingsRepository,
    private val files: FileStore,
) {
    private val logger = Logger.getLogger(CurriculumSource::class.java.name)
    private val lock = Mutex()
    private var cached: Pair<String?, Curriculum>? = null

    suspend fun current(): Curriculum =
        lock.withLock {
            val path =
                settings.settings
                    .first()
                    .preferences.curriculumFile
            cached?.takeIf { it.first == path }?.second
                ?: withContext(Dispatchers.IO) { load(path) }.also { cached = path to it }
        }

    private fun load(path: String?): Curriculum {
        if (path == null) return CurriculumParser.bundled()
        return try {
            CurriculumParser.parse(files.file(path).readText())
        } catch (e: IOException) {
            fallBack(e)
        } catch (e: IllegalArgumentException) {
            fallBack(e)
        }
    }

    private fun fallBack(cause: Exception): Curriculum {
        logger.log(Level.WARNING, "Konu listesi okunamadı, uygulamadaki liste kullanılıyor", cause)
        return CurriculumParser.bundled()
    }
}
