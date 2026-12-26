package com.yanlisdefteri.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class SubjectTest {
    @Test
    fun `dersler LGS sırasıyla ve doğru adlarla gelir`() {
        val expected =
            listOf(
                Triple("MATH", "Matematik", "Matematik"),
                Triple("SCIENCE", "Fen Bilimleri", "Fen"),
                Triple("TURKISH", "Türkçe", "Türkçe"),
                Triple("HISTORY", "T.C. İnkılap Tarihi ve Atatürkçülük", "İnkılap"),
                Triple("RELIGION", "Din Kültürü ve Ahlak Bilgisi", "Din Kültürü"),
                Triple("ENGLISH", "İngilizce", "İngilizce"),
            )

        assertEquals(expected, Subject.entries.map { Triple(it.name, it.displayName, it.shortName) })
    }
}
