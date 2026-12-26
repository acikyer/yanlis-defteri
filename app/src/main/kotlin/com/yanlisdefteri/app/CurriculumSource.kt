package com.yanlisdefteri.app

import com.yanlisdefteri.app.ui.reportFailure
import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.curriculum.CurriculumParser
import com.yanlisdefteri.data.settings.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.io.File
import java.io.IOException

/** Ayarlardaki konu listesi dosyası; dosya yoksa ya da bozuksa uygulamayla gelen liste. */
class CurriculumSource(
    settings: Flow<AppSettings>,
    private val fileOf: (String) -> File,
) {
    private var cached: Pair<String?, Curriculum>? = null

    val curriculum: Flow<Curriculum> =
        settings
            .map { it.preferences.curriculumFile }
            .distinctUntilChanged()
            .map(::load)
            .flowOn(Dispatchers.IO)

    @Synchronized
    private fun load(path: String?): Curriculum {
        cached?.takeIf { it.first == path }?.let { return it.second }
        return try {
            val list = if (path == null) CurriculumParser.bundled() else CurriculumParser.parse(fileOf(path).readText())
            cached = path to list
            list
        } catch (e: IOException) {
            fallback(e)
        } catch (e: IllegalArgumentException) {
            fallback(e)
        }
    }

    private fun fallback(error: Exception): Curriculum {
        reportFailure(error)
        return CurriculumParser.bundled()
    }
}
