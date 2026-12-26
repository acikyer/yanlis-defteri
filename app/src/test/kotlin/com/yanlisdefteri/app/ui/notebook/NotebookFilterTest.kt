package com.yanlisdefteri.app.ui.notebook

import com.yanlisdefteri.app.testing.TODAY
import com.yanlisdefteri.app.testing.question
import com.yanlisdefteri.app.testing.sampleQuestions
import com.yanlisdefteri.core.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class NotebookFilterTest {
    private val all = sampleQuestions()

    private fun ids(filter: NotebookFilter) = filter.apply(all, TODAY).map { it.id }

    @Test
    fun emptyFilterShowsEverythingNewestFirst() {
        assertEquals(listOf(2L, 1L, 3L, 4L), ids(NotebookFilter()))
        assertFalse(NotebookFilter().isActive)
    }

    @Test
    fun eachCriterionNarrowsTheList() {
        assertEquals(listOf(2L, 1L), ids(NotebookFilter(subject = Subject.MATH)))
        assertEquals(listOf(1L, 3L), ids(NotebookFilter(topicIds = setOf("Olasılık", "Basınç"))))
        assertEquals(listOf(3L), ids(NotebookFilter(bookName = "Yeni nesil deneme")))
        assertEquals(listOf(2L, 1L, 4L), ids(NotebookFilter(testName = "Test 62")))
        assertEquals(listOf(1L, 3L), ids(NotebookFilter(reasons = setOf(MistakeReason.CALCULATION, MistakeReason.CARELESSNESS))))
        assertEquals(emptyList<Long>(), ids(NotebookFilter(subject = Subject.MATH, topicIds = setOf("Basınç"))))
    }

    @Test
    fun weekStartsOnMondayAndEndsOnSunday() {
        val monday = LocalDate.of(2026, 12, 21)
        assertTrue(DateFilter.ThisWeek.contains(monday, TODAY))
        assertFalse(DateFilter.ThisWeek.contains(monday.minusDays(1), TODAY))
        assertTrue(DateFilter.ThisWeek.contains(monday.plusDays(6), TODAY))
        assertFalse(DateFilter.ThisWeek.contains(monday.plusDays(7), TODAY))
        assertTrue(DateFilter.ThisWeek.contains(monday, monday))
    }

    @Test
    fun monthNeedsSameYearAndRangeIncludesBothEnds() {
        assertTrue(DateFilter.ThisMonth.contains(LocalDate.of(2026, 12, 1), TODAY))
        assertFalse(DateFilter.ThisMonth.contains(LocalDate.of(2025, 12, 25), TODAY))
        assertEquals(listOf(2L, 1L, 3L), ids(NotebookFilter(date = DateFilter.ThisMonth)))
        val range = DateFilter.Range(TODAY.minusDays(40), TODAY.minusDays(2))
        assertEquals(listOf(3L, 4L), ids(NotebookFilter(date = range)))
    }

    @Test
    fun subjectCountsSkipSubjectsWithoutQuestions() {
        assertEquals(listOf(Subject.MATH to 2, Subject.SCIENCE to 1, Subject.TURKISH to 1), subjectCounts(all))
    }

    @Test
    fun changingSubjectOrBookDropsDependentChoices() {
        val filter = NotebookFilter(topicIds = setOf("Olasılık", "Basınç"), bookName = "a", testName = "t")
        assertEquals(setOf("Basınç"), filter.withSubject(Subject.SCIENCE, all, emptyMap()).topicIds)
        assertEquals(filter.topicIds, filter.withSubject(null, all, emptyMap()).topicIds)
        assertEquals(null, filter.withBook("b").testName)
        assertEquals("t", filter.withBook("a").testName)
    }

    @Test
    fun optionsComeFromSavedQuestions() {
        assertEquals(listOf("Basınç"), topicOptions(all, Subject.SCIENCE, emptyMap()).map { it.name })
        assertEquals(listOf("Soru bankası", "Yeni nesil deneme"), bookOptions(all))
        assertEquals(listOf("Deneme 3"), testOptions(all, "Yeni nesil deneme"))
        assertEquals(listOf("Deneme 3", "Test 62"), testOptions(all + question(9, "x", test = null), null))
    }

    @Test
    fun filterSurvivesEncoding() {
        val filters =
            listOf(
                NotebookFilter(),
                NotebookFilter(
                    Subject.MATH,
                    setOf("a=1", "b"),
                    "Kitap = 2",
                    "7",
                    DateFilter.Range(TODAY.minusDays(3), TODAY),
                    setOf(MistakeReason.TIME),
                ),
                NotebookFilter(date = DateFilter.ThisWeek),
                NotebookFilter(date = DateFilter.ThisMonth),
            )
        filters.forEach { assertEquals(it, decodeFilter(it.encode())) }
    }

    @Test
    fun selectedTopicWithoutQuestionsStaysListedWithItsCatalogName() {
        val catalog = mapOf(Subject.MATH to listOf(NotebookTopic("m.uslu", "Üslü İfadeler")))

        val options = topicOptions(all, Subject.MATH, catalog, setOf("m.uslu"))

        assertEquals("Üslü İfadeler", options.single { it.id == "m.uslu" }.name)
        assertEquals(
            setOf("m.uslu"),
            NotebookFilter(topicIds = setOf("m.uslu")).withSubject(Subject.MATH, all, catalog).topicIds,
        )
    }

    @Test
    fun booksAndTestsSortByTurkishLettersAndNumbers() {
        val names = listOf("Test 10", "Zor", "Test 2", "İleri", "Çıkmış", "Deneme", "Ilık", "Test 02 ek")
        val questions = names.mapIndexed { index, name -> question(index + 1L, "a", book = name, test = name) }
        val expected = listOf("Çıkmış", "Deneme", "Ilık", "İleri", "Test 2", "Test 02 ek", "Test 10", "Zor")

        assertEquals(expected, bookOptions(questions))
        assertEquals(expected, testOptions(questions, null))
    }
}
