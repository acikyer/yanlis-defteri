package com.yanlisdefteri.app.paper

import android.net.Uri
import com.yanlisdefteri.core.sheet.QuestionSize
import com.yanlisdefteri.core.sheet.SheetLayout
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/** Kayıtlı soruları istenen sırada verir; silinmiş ya da kaydedilmemiş kimlikler sonuçta yer almaz. */
interface PaperQuestions {
    suspend fun byIds(ids: List<String>): List<PaperQuestion>
}

interface PaperSettingsStore {
    val settings: Flow<PaperSettings>

    /** Yalnız kâğıt ayarları ekranının alanlarını yazar: başlık, logo, tarih, ad, sayfa, kaynak, boşluk, kenar. */
    suspend fun save(settings: PaperSettings)

    suspend fun setLayout(layout: SheetLayout)

    suspend fun setShowQrCode(show: Boolean)

    /** Seçilen görseli [save] edilene kadar geçici klasörde tutar; açılamazsa null. */
    suspend fun importLogo(source: Uri): File?
}

/** Hazırlanan kâğıttaki sorular; uygulama kapansa da durur. */
interface PaperDraft {
    val entries: StateFlow<List<PaperEntry>>

    /** Zaten listede olanları atlar, yenileri sona ekler. */
    fun add(ids: List<String>)

    fun remove(id: String)

    fun move(
        from: Int,
        to: Int,
    )

    fun setSize(
        id: String,
        size: QuestionSize,
    )

    /** Defterden silinmiş soruları ayıklar. */
    fun retain(ids: Set<String>)
}
