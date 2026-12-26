package com.yanlisdefteri.app.ui.topics

import com.yanlisdefteri.core.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookStatsTest {
    private fun tests(vararg names: String) = bookSummaries(names.map { record(book = "K", test = it) }).single().tests

    @Test
    fun recordsWithoutBookNameAreSkipped() {
        assertEquals(emptyList<BookSummary>(), bookSummaries(emptyList()))
        assertEquals(emptyList<BookSummary>(), bookSummaries(listOf(record(), record(book = ""), record(book = "  "))))
    }

    @Test
    fun learnedRecordsCountAndMissingTestsAreCounted() {
        val book =
            bookSummaries(
                listOf(
                    record(book = "K", test = "1", learned = true),
                    record(book = "K"),
                    record(book = "K", test = " "),
                ),
            ).single()

        assertEquals(3, book.total)
        assertEquals(listOf(TestCount("1", 1)), book.tests)
        assertEquals(2, book.withoutTest)
    }

    @Test
    fun exactBookNameIsTheGroupKey() {
        val names = bookSummaries(listOf(record(book = "Fen"), record(book = "fen"), record(book = "Fen "))).map { it.name }

        assertEquals(setOf("Fen", "fen", "Fen "), names.toSet())
    }

    @Test
    fun subjectsAreDistinctByFrequencyAndNullIsSkipped() {
        val subjects = listOf(Subject.MATH, Subject.SCIENCE, Subject.SCIENCE, null)

        val book = bookSummaries(subjects.map { record(book = "K", subject = it) }).single()

        assertEquals(listOf(Subject.SCIENCE, Subject.MATH), book.subjects)
    }

    @Test
    fun testsSortByCountThenNaturalOrder() {
        val result = tests("Test 10", "Test 9", "Test 2", "Test 30", "Test 30")

        assertEquals(listOf("Test 30", "Test 2", "Test 9", "Test 10"), result.map { it.name })
        assertEquals(2, result.first().count)
    }

    @Test
    fun bareNumbersSortAsTestNumbers() {
        assertEquals(listOf("9", "Test 10", "11"), tests("11", "Test 10", "9").map { it.name })
        assertEquals(listOf("Deneme 2", "62"), tests("62", "Deneme 2").map { it.name })
    }

    @Test
    fun booksSortByTotalThenTurkishName() {
        val records = listOf("Zambak", "Çınar", "Ceviz", "Dere", "Çok", "Çok").map { record(book = it) }

        assertEquals(listOf("Çok", "Ceviz", "Çınar", "Dere", "Zambak"), bookSummaries(records).map { it.name })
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
}
