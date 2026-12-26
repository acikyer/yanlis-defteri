package com.yanlisdefteri.app.paper

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class AutoTitleTest {
    private fun question(subject: String) = PaperQuestion(1, subject, null, "", File("x"), 1, 1, false)

    @Test
    fun oneSubjectNamesTheSheet() {
        assertEquals("Matematik yanlışları", autoTitle(listOf(question("Matematik"), question("Matematik"))))
    }

    @Test
    fun mixedSubjectsUseTheGeneralTitle() {
        assertEquals("Yanlış sorularım", autoTitle(listOf(question("Matematik"), question("Türkçe"))))
    }

    @Test
    fun noQuestionsUseTheGeneralTitle() {
        assertEquals("Yanlış sorularım", autoTitle(emptyList()))
    }
}
