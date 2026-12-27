package com.yanlisdefteri.app.testing.seed

import com.yanlisdefteri.core.model.MistakeReason

/** `SampleNotebook` adlarının uygulamadaki konu ve hata nedeni karşılıkları. */
object SampleTags {
    private val topicIds =
        mapOf(
            "Üçgenler" to "mat.ucgenler",
            "Üslü İfadeler" to "mat.uslu-ifadeler",
            "Olasılık" to "mat.basit-olaylarin-olma-olasiligi",
            "Basınç" to "fen.basinc",
            "DNA ve Genetik Kod" to "fen.dna-ve-genetik-kod",
            "Mevsimler" to "fen.mevsimlerin-olusumu",
            "Paragraf" to "tur.ana-fikir-ve-ana-duygu",
            "Fiilimsiler" to "tur.fiilimsi",
            "Cümlenin Ögeleri" to "tur.cumlenin-ogeleri",
            "Bir Kahraman Doğuyor" to "ink.mustafa-kemalin-askerlik-hayati",
            "Millî Uyanış" to "ink.kuva-yi-milliye",
            "Kader İnancı" to "din.kader-ve-kaza-inanci",
            "Zekât ve Sadaka" to "din.zekat-ve-sadaka-ibadeti",
            "Friendship" to "ing.friendship",
            "Teen Life" to "ing.teen-life",
            "The Internet" to "ing.the-internet",
        )

    private val reasons =
        mapOf(
            "Dikkatsizlik" to MistakeReason.CARELESSNESS,
            "Konuyu bilmiyorum" to MistakeReason.MISSING_KNOWLEDGE,
            "İşlem hatası" to MistakeReason.CALCULATION,
            "Soruyu yanlış okudum" to MistakeReason.MISUNDERSTANDING,
            "Süre yetmedi" to MistakeReason.TIME,
        )

    fun topicId(name: String): String = topicIds.getValue(name)

    fun reason(name: String): MistakeReason = reasons.getValue(name)
}
