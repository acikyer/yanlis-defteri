package com.yanlisdefteri.app.ui.notebook

import com.yanlisdefteri.app.testing.TODAY
import com.yanlisdefteri.app.testing.question
import com.yanlisdefteri.app.testing.sampleQuestions
import com.yanlisdefteri.app.testing.testCurriculum
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.notebook.DateFilter
import com.yanlisdefteri.core.notebook.EntryFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class NotebookFilterTest {
    private val all = sampleQuestions()

    private fun ids(filter: EntryFilter) = filter.matching(all, TODAY).map { it.id }

    @Test
    fun filteringKeepsTheOrderOfTheSource() {
        assertEquals(listOf("1", "2", "3", "4"), ids(EntryFilter()))
        assertEquals(listOf("1", "3"), ids(EntryFilter(reasons = setOf(MistakeReason.CALCULATION, MistakeReason.CARELESSNESS))))
        assertFalse(EntryFilter().isActive)
    }

    @Test
    fun subjectCountsSkipSubjectsWithoutQuestionsAndQuestionsWithoutSubject() {
        val questions = all + question("9", null, subject = null)

        assertEquals(listOf(Subject.MATH to 2, Subject.SCIENCE to 1, Subject.TURKISH to 1), subjectCounts(questions))
        assertEquals(listOf("1", "2"), EntryFilter(subject = Subject.MATH).matching(questions, TODAY).map { it.id })
    }

    @Test
    fun changingSubjectOrBookDropsDependentChoices() {
        val filter = EntryFilter(topicIds = setOf("Olasılık", "Basınç"), book = "a", test = "t")
        assertEquals(setOf("Basınç"), filter.withSubject(Subject.SCIENCE, all, testCurriculum).topicIds)
        assertEquals(filter.topicIds, filter.withSubject(null, all, testCurriculum).topicIds)
        assertEquals(null, filter.withBook("b").test)
        assertEquals("t", filter.withBook("a").test)
    }

    @Test
    fun optionsComeFromSavedQuestions() {
        assertEquals(listOf("Basınç"), topicOptions(all, Subject.SCIENCE, testCurriculum).map { it.name })
        assertEquals(listOf("Soru bankası", "Yeni nesil deneme"), bookOptions(all))
        assertEquals(listOf("Deneme 3"), testOptions(all, "Yeni nesil deneme"))
        assertEquals(listOf("Deneme 3", "Test 62"), testOptions(all + question("9", "x", test = null), null))
    }

    @Test
    fun filterSurvivesEncoding() {
        val filters =
            listOf(
                EntryFilter(),
                EntryFilter(
                    Subject.MATH,
                    setOf("a=1", "b"),
                    "Kitap = 2",
                    "7",
                    DateFilter.Custom(TODAY.minusDays(3), TODAY),
                    setOf(MistakeReason.TIME),
                ),
                EntryFilter(date = DateFilter.Custom(null, TODAY)),
                EntryFilter(date = DateFilter.Custom(TODAY, null)),
                EntryFilter(date = DateFilter.ThisWeek),
                EntryFilter(date = DateFilter.ThisMonth),
            )
        filters.forEach { assertEquals(it, decodeFilter(it.encode())) }
    }

    @Test
    fun selectedTopicWithoutQuestionsStaysListedWithItsCatalogName() {
        val options = topicOptions(all, Subject.MATH, testCurriculum, setOf("Üslü İfadeler"))

        assertEquals("Üslü İfadeler", options.single { it.id == "Üslü İfadeler" }.name)
        assertEquals(
            setOf("Üslü İfadeler"),
            EntryFilter(topicIds = setOf("Üslü İfadeler")).withSubject(Subject.MATH, all, testCurriculum).topicIds,
        )
    }

    @Test
    fun booksAndTestsSortByTurkishLettersAndNumbers() {
        val names = listOf("Test 10", "Zor", "Test 2", "İleri", "Çıkmış", "Deneme", "Ilık", "Test 02 ek")
        val questions = names.mapIndexed { index, name -> question("$index", "a", book = name, test = name) }
        val expected = listOf("Çıkmış", "Deneme", "Ilık", "İleri", "Test 2", "Test 02 ek", "Test 10", "Zor")

        assertEquals(expected, bookOptions(questions))
        assertEquals(expected, testOptions(questions, null))
    }
}
