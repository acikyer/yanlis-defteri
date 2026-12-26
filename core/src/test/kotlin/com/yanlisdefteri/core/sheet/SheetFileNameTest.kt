package com.yanlisdefteri.core.sheet

import com.yanlisdefteri.core.day
import com.yanlisdefteri.core.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Test

class SheetFileNameTest {
    private val date = day("2026-12-25")

    @Test
    fun namesFromSubjects() {
        assertEquals("Matematik yanlışları 25.12.2026.pdf", SheetFileName.of(listOf(Subject.MATH, Subject.MATH), date))
        assertEquals("İnkılap Tarihi yanlışları 25.12.2026.png", SheetFileName.of(listOf(Subject.HISTORY), date, "png"))
        assertEquals("Yanlışlar 25.12.2026.pdf", SheetFileName.of(listOf(Subject.MATH, Subject.SCIENCE), date))
        assertEquals("Yanlışlar 25.12.2026.pdf", SheetFileName.of(listOf(Subject.MATH, null), date))
        assertEquals("Yanlışlar 25.12.2026.pdf", SheetFileName.of(emptyList<Subject>(), date))
    }

    @Test
    fun cleansCustomTitles() {
        assertEquals("a b c d 25.12.2026.pdf", SheetFileName.of("../a/b\\c:*?\"<>|\n d..", date).removePrefix(" "))
        assertEquals("Yanlışlar 25.12.2026.pdf", SheetFileName.of(" /. ", date))
        assertEquals("${"x".repeat(80)} 25.12.2026.pdf", SheetFileName.of("x".repeat(300), date))
    }

    @Test
    fun cuttingALongTitleNeverSplitsASurrogatePair() {
        val name = SheetFileName.of("x".repeat(79) + "\uD83D\uDE00 son", date)

        assertEquals("${"x".repeat(79)} 25.12.2026.pdf", name)
    }
}
