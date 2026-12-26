package com.yanlisdefteri.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ModelTest {
    @Test
    fun subjectNamesMatchThePlan() {
        assertEquals(
            listOf("Matematik", "Fen Bilimleri", "Türkçe", "İnkılap Tarihi", "Din Kültürü", "İngilizce"),
            Subject.entries.map { it.mediumName },
        )
        assertEquals(
            listOf("Matematik", "Fen", "Türkçe", "İnkılap", "Din Kültürü", "İngilizce"),
            Subject.entries.map { it.shortName },
        )
        assertEquals("T.C. İnkılap Tarihi ve Atatürkçülük", Subject.HISTORY.displayName)
        assertEquals("Din Kültürü ve Ahlak Bilgisi", Subject.RELIGION.displayName)
    }

    @Test
    fun tagNamesAreTurkish() {
        val kinds = listOf("Metin", "Şekil", "Tablo veya grafik", "Günlük hayat")
        assertEquals(kinds, QuestionKind.entries.map { it.displayName })
        assertEquals(
            listOf("Bilgi eksiği", "İşlem hatası", "Dikkatsizlik", "Yanlış anlama", "Süre"),
            MistakeReason.entries.map { it.displayName },
        )
        assertEquals(listOf("Kolay", "Orta", "Zor"), Difficulty.entries.map { it.displayName })
    }

    @Test
    fun retakeCodesRoundTrip() {
        val all =
            PageEdge.entries.map { RetakeReason.EdgeCut(it) } + RetakeReason.EdgeCut(null) +
                listOf(
                    RetakeReason.HandCovering,
                    RetakeReason.Blurry,
                    RetakeReason.Glare,
                    RetakeReason.LowResolution,
                    RetakeReason.NoQuestion,
                    RetakeReason.Unclear,
                )
        all.forEach { assertEquals(it, RetakeReason.fromCode(it.code)) }
        assertEquals(all.size, all.map { it.code }.toSet().size)
        assertNull(RetakeReason.fromCode("x"))
    }

    @Test
    fun edgeReasonNamesTheEdge() {
        assertEquals("Sol kenar kesik", RetakeReason.EdgeCut(PageEdge.LEFT).title)
        assertEquals("Soru kesik", RetakeReason.EdgeCut(null).title)
    }
}
