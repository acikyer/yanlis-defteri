package com.yanlisdefteri.app.paper

import android.net.Uri
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/** Kayıtlı soruları kâğıda basılacak biçimde verir; silinmiş kimlikler sonuçta yer almaz. */
interface PaperQuestions {
    suspend fun byIds(ids: List<Long>): List<PaperQuestion>
}

interface PaperSettingsStore {
    val settings: Flow<PaperSettings>

    suspend fun save(settings: PaperSettings)

    /** Seçilen görseli uygulama klasörüne kopyalar; açılamazsa null. */
    suspend fun importLogo(source: Uri): File?
}

/** Hazırlanan kâğıttaki sorular; uygulama kapansa da durur. */
interface PaperDraft {
    val entries: StateFlow<List<PaperEntry>>

    /** Zaten listede olanları atlar, yenileri sona ekler. */
    fun add(ids: List<Long>)

    fun remove(id: Long)

    fun move(
        from: Int,
        to: Int,
    )

    fun setScale(
        id: Long,
        scale: PaperScale,
    )

    /** Defterden silinmiş soruları ayıklar. */
    fun retain(ids: Set<Long>)
}
