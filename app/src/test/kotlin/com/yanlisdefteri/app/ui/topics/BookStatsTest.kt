package com.yanlisdefteri.app.ui.topics

import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.report.TestCount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookStatsTest {
    private fun tests(vararg names: String) = bookSummaries(names.map { entry(book = "K", test = it) }).single().tests

    @Test
    fun recordsWithoutBookNameAreSkipped() {
        assertEquals(emptyList<BookSummary>(), bookSummaries(emptyList()))
        assertEquals(emptyList<BookSummary>(), bookSummaries(listOf(entry(), entry(book = "  "))))
    }

    @Test
    fun learnedRecordsCountAndMissingTestsAreCounted() {
        val book =
            bookSummaries(
                listOf(
                    entry(book = "K", test = "1", learned = true),
                    entry(book = "K"),
                    entry(book = "K", test = " "),
                ),
            ).single()

        assertEquals(3, book.total)
        assertEquals(listOf(TestCount("1", 1)), book.tests)
        assertEquals(2, book.withoutTest)
    }

    @Test
    fun spellingVariantsAreOneBookWithTheSubjectsOfAll() {
        val book =
            bookSummaries(
                listOf(
                    entry(book = "Fen Bankası", subject = Subject.SCIENCE),
                    entry(book = "fen  bankası ", subject = Subject.SCIENCE),
                    entry(book = "FEN BANKASI", subject = Subject.MATH),
                ),
            ).single()

        assertEquals("Fen Bankası", book.name)
        assertEquals(listOf(Subject.SCIENCE, Subject.MATH), book.subjects)
    }

    @Test
    fun subjectsAreDistinctByFrequencyAndNullIsSkipped() {
        val subjects = listOf(Subject.MATH, Subject.SCIENCE, Subject.SCIENCE, null)

        val book = bookSummaries(subjects.map { entry(book = "K", subject = it) }).single()

        assertEquals(listOf(Subject.SCIENCE, Subject.MATH), book.subjects)
    }

    @Test
    fun testsSortByCountThenNaturalOrder() {
        val result = tests("Test 10", "Test 9", "Test 2", "Test 30", "Test 30")

        assertEquals(listOf("Test 30", "Test 2", "Test 9", "Test 10"), result.map { it.test })
        assertEquals(2, result.first().count)
    }

    @Test
    fun bareNumbersSortAsTestNumbers() {
        assertEquals(listOf("9", "Test 10", "11"), tests("11", "Test 10", "9").map { it.test })
        assertEquals(listOf("Deneme 2", "62"), tests("62", "Deneme 2").map { it.test })
    }

    @Test
    fun booksSortByTotalThenTurkishName() {
        val entries = listOf("Zambak", "Çınar", "Ceviz", "Dere", "Çok", "Çok").map { entry(book = it) }

        assertEquals(listOf("Çok", "Ceviz", "Çınar", "Dere", "Zambak"), bookSummaries(entries).map { it.name })
    }

    @Test
    fun onlyDigitsAreATestNumber() {
        assertTrue(isTestNumber("62"))
        listOf("", "Test 62", "6a", "Deneme").forEach { assertFalse(it, isTestNumber(it)) }
    }

    @Test
    fun digitNameKeepsItsDigitsOnlyWhenItsLabelWouldRepeat() {
        assertTrue(showsAsTestNumber("62", listOf("62", "Test 61")))
        assertFalse(showsAsTestNumber("62", listOf("62", "Test 62")))
        assertFalse(showsAsTestNumber("Test 62", listOf("62", "Test 62")))
    }

    @Test
    fun digitNameKeepsItsDigitsBesideAnySpellingOfItsLabel() {
        listOf("test 62", "TEST  62", " Test 62 ").forEach {
            assertFalse(it, showsAsTestNumber("62", listOf("62", it)))
        }
    }
}
