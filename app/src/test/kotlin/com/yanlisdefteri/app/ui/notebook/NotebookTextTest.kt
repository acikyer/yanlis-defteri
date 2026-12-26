package com.yanlisdefteri.app.ui.notebook

import com.yanlisdefteri.app.testing.TODAY
import com.yanlisdefteri.app.testing.question
import com.yanlisdefteri.app.testing.sampleQuestions
import com.yanlisdefteri.app.testing.testCurriculum
import com.yanlisdefteri.core.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.util.TimeZone

class NotebookTextTest {
    private val all = sampleQuestions()

    private fun search(query: String) = searchNotebook(all, testCurriculum, query).map { it.question.id }

    @Test
    fun searchIgnoresTurkishCaseDifferences() {
        assertEquals(listOf("1"), search("İŞLEM"))
        assertEquals(listOf("3"), search("BASINÇ"))
        assertEquals(listOf("3"), search("basinç"))
        assertEquals(emptyList<String>(), search("basinc"))
    }

    @Test
    fun searchesSubjectTopicBookTestAndReason() {
        assertEquals(listOf("3"), search("fen"))
        assertEquals(listOf("4"), search("paragraf"))
        assertEquals(listOf("3"), search("yeni nesil"))
        assertEquals(listOf("3"), search("deneme 3"))
        assertEquals(listOf("3"), search("dikkat"))
    }

    @Test
    fun everyWordMustMatchAndBlankQueryFindsNothing() {
        assertEquals(listOf("1"), search("  matematik   olasılık "))
        assertEquals(emptyList<String>(), search("matematik basınç"))
        assertEquals(emptyList<String>(), search("   "))
    }

    @Test
    fun reviewStatusDependsOnDistance() {
        fun status(
            next: LocalDate?,
            learned: Boolean = false,
        ) = reviewStatus(question("1", "a", nextReviewOn = next, learned = learned), TODAY)
        assertEquals(ReviewStatus.Today, status(TODAY.minusDays(5)))
        assertEquals(ReviewStatus.Today, status(TODAY))
        assertEquals(ReviewStatus.Tomorrow, status(TODAY.plusDays(1)))
        assertEquals(ReviewStatus.InDays(3), status(TODAY.plusDays(3)))
        assertEquals(ReviewStatus.Learned, status(TODAY, learned = true))
        assertEquals(null, status(null))
    }

    @Test
    fun yearIsWrittenOnlyForOtherYears() {
        assertEquals("25 Aralık", formatDay(TODAY, TODAY))
        assertEquals("3 Ocak 2025", formatDay(LocalDate.of(2025, 1, 3), TODAY))
    }

    @Test
    fun pickerDaysDoNotShiftWithDeviceTimeZone() {
        val original = TimeZone.getDefault()
        try {
            listOf("Pacific/Kiritimati", "America/Los_Angeles", "Europe/Istanbul").forEach { zone ->
                TimeZone.setDefault(TimeZone.getTimeZone(zone))
                assertEquals(TODAY, pickerDay(pickerMillis(TODAY)))
                assertEquals(TODAY, pickerDay(1_798_156_800_000L))
            }
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun emptyPatchIsDetected() {
        assertEquals(true, TagPatch().isEmpty)
        assertEquals(false, TagPatch(subject = Subject.MATH).isEmpty)
    }
}
