package com.yanlisdefteri.app.e2e

import com.yanlisdefteri.app.testing.samples.SampleNotebook
import com.yanlisdefteri.core.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SampleNotebookTest {
    private val notebook = SampleNotebook()

    @Test
    fun hasFortyEightQuestionsSpreadOverAllSubjects() {
        assertEquals(48, notebook.entries.size)
        assertEquals(Subject.entries.associateWith { 8 }, notebook.entries.groupingBy { it.subject }.eachCount())
        assertEquals(LocalDate.of(2026, 12, 26), notebook.today)
        assertEquals(notebook.entries, SampleNotebook().entries)
    }

    @Test
    fun coversOverdueTodayFutureAndLearnedReviews() {
        val reviews = notebook.entries.map { it.review }

        assertTrue(reviews.any { it.due < notebook.today })
        assertTrue(reviews.any { it.due == notebook.today })
        assertTrue(reviews.any { it.due > notebook.today })
        assertTrue(reviews.any { it.learned })
        assertTrue(reviews.any { !it.learned })
    }
}
