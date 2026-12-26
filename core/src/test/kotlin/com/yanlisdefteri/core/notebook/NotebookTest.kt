package com.yanlisdefteri.core.notebook

import com.yanlisdefteri.core.curriculum.CurriculumParser
import com.yanlisdefteri.core.day
import com.yanlisdefteri.core.entry
import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotebookTest {
    private val today = day("2026-12-26")
    private val entries =
        listOf(
            entry("1", "2026-12-21", book = "Yeni Nesil", test = "Deneme 1", reason = MistakeReason.TIME),
            entry("2", "2026-12-20", book = "Işık Yayınları", test = "Test 2", topic = "mat.uslu-ifadeler"),
            entry(
                "3",
                "2026-11-30",
                subject = Subject.SCIENCE,
                topic = "fen.basinc",
                reason = MistakeReason.CARELESSNESS,
            ),
            entry("4", "2026-12-01", subject = null, topic = null),
        )

    private fun ids(filter: EntryFilter) = filter.apply(entries, today).map { it.id }

    @Test
    fun filtersByEachField() {
        assertEquals(listOf("1", "2", "3", "4"), ids(EntryFilter()))
        assertEquals(listOf("1", "2"), ids(EntryFilter(subject = Subject.MATH)))
        assertEquals(listOf("2", "3"), ids(EntryFilter(topicIds = setOf("mat.uslu-ifadeler", "fen.basinc"))))
        assertEquals(listOf("2"), ids(EntryFilter(book = "IŞIK YAYINLARI")))
        assertEquals(listOf("1"), ids(EntryFilter(test = "deneme 1")))
        val reasons = setOf(MistakeReason.TIME, MistakeReason.CARELESSNESS)
        assertEquals(listOf("1", "3"), ids(EntryFilter(reasons = reasons)))
        assertEquals(listOf("1"), ids(EntryFilter(subject = Subject.MATH, reasons = setOf(MistakeReason.TIME))))
    }

    @Test
    fun filtersByDate() {
        assertEquals(listOf("1"), ids(EntryFilter(date = DateFilter.ThisWeek)))
        assertEquals(listOf("1", "2", "4"), ids(EntryFilter(date = DateFilter.ThisMonth)))
        assertEquals(listOf("2", "4"), ids(EntryFilter(date = DateFilter.Custom(day("2026-12-01"), day("2026-12-20")))))
        assertEquals(listOf("3"), ids(EntryFilter(date = DateFilter.Custom(null, day("2026-11-30")))))
        assertEquals(listOf("1"), ids(EntryFilter(date = DateFilter.Custom(day("2026-12-21"), null))))
    }

    private val search = EntrySearch(CurriculumParser.bundled())

    private fun highlighted(hit: SearchHit) =
        hit.matches.associate { match -> match.field to match.ranges.map { match.text.substring(it) } }

    @Test
    fun searchFoldsTurkishLettersAndReturnsRanges() {
        val hit = search.search(entries, "IŞIK").single()
        assertEquals("2", hit.entry.id)
        assertEquals(mapOf(SearchField.BOOK to listOf("Işık")), highlighted(hit))
        val topic = search.search(entries, "üslü İFADE").single()
        assertEquals(mapOf(SearchField.TOPIC to listOf("Üslü", "İfade")), highlighted(topic))
        assertTrue(search.search(entries, "isik").isEmpty())
    }

    @Test
    fun dottedAndDotlessIAreOneLetter() {
        val books =
            listOf(
                entry("a", subject = Subject.ENGLISH, topic = "ing.the-internet"),
                entry("b", book = "LIMIT YAYINLARI"),
            )
        val internet = search.search(books, "internet").single()
        assertEquals(mapOf(SearchField.TOPIC to listOf("Internet")), highlighted(internet))
        listOf("limit", "lımıt", "LİMİT").forEach {
            val hit = search.search(books, it).single()
            assertEquals(mapOf(SearchField.BOOK to listOf("LIMIT")), highlighted(hit))
        }
    }

    @Test
    fun searchCoversSubjectTestAndReason() {
        assertEquals(listOf("3"), search.search(entries, "fen bil").map { it.entry.id })
        assertEquals(listOf("1"), search.search(entries, "deneme").map { it.entry.id })
        assertEquals(listOf("3"), search.search(entries, "dikkatsiz").map { it.entry.id })
    }

    @Test
    fun everyWordMustMatchSomewhere() {
        assertEquals(listOf("1"), search.search(entries, "  matematik   süre ").map { it.entry.id })
        assertTrue(search.search(entries, "matematik basınç").isEmpty())
    }

    @Test
    fun blankQueryReturnsAllWithoutHighlights() {
        val hits = search.search(entries, "  ")
        assertEquals(4, hits.size)
        assertTrue(hits.all { it.matches.isEmpty() })
    }

    @Test
    fun overlappingRangesAreMerged() {
        val hit = search.search(entries, "nesil esi").single()
        assertEquals(listOf("Nesil"), highlighted(hit)[SearchField.BOOK])
    }
}
