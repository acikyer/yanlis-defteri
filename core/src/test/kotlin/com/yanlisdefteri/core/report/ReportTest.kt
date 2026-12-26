package com.yanlisdefteri.core.report

import com.yanlisdefteri.core.day
import com.yanlisdefteri.core.entry
import com.yanlisdefteri.core.model.ReviewEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReportTest {
    private fun headline(
        mistakes: Int,
        solved: Int,
    ) = WeeklyReports.headline(WeekStats(10 + mistakes, 10 + solved), WeekStats(10, 10))

    @Test
    fun headlineCoversEverySign() {
        assertEquals("Geçen haftadan 4 yanlış az, 3 çözüm fazla", headline(-4, 3))
        assertEquals("Geçen haftadan 4 yanlış az, 3 çözüm az", headline(-4, -3))
        assertEquals("Geçen haftadan 4 yanlış fazla, 3 çözüm fazla", headline(4, 3))
        assertEquals("Geçen haftadan 4 yanlış fazla, 3 çözüm az", headline(4, -3))
        assertEquals("Geçen haftadan 2 yanlış az, çözüm sayısı aynı", headline(-2, 0))
        assertEquals("Geçen haftadan 2 yanlış fazla, çözüm sayısı aynı", headline(2, 0))
        assertEquals("Geçen haftadan 1 çözüm fazla, yanlış sayısı aynı", headline(0, 1))
        assertEquals("Geçen haftadan 1 çözüm az, yanlış sayısı aynı", headline(0, -1))
        assertEquals("Geçen haftayla aynı: yanlış ve çözüm sayısı değişmedi", headline(0, 0))
        assertEquals("İlk haftan: 3 yanlış, 0 çözüm", WeeklyReports.headline(WeekStats(3, 0), null))
    }

    @Test
    fun weekStartsOnMonday() {
        assertEquals(day("2026-12-21"), WeeklyReports.weekStart(day("2026-12-21")))
        assertEquals(day("2026-12-21"), WeeklyReports.weekStart(day("2026-12-27")))
        assertEquals(day("2026-12-28"), WeeklyReports.weekStart(day("2027-01-03")))
    }

    @Test
    fun countsWeekAndComparesWithPrevious() {
        val entries =
            listOf(
                entry("1", "2026-12-14", topic = "a"),
                entry("2", "2026-12-20", topic = "a"),
                entry("3", "2026-12-21", topic = "b"),
                entry("4", "2026-12-27", topic = "c"),
                entry("5", "2026-12-28", topic = "d"),
            )
        val events =
            listOf(
                ReviewEvent("1", day("2026-12-22"), solved = true),
                ReviewEvent("1", day("2026-12-23"), solved = true),
                ReviewEvent("2", day("2026-12-23"), solved = false),
                ReviewEvent("3", day("2026-12-24"), solved = false),
            )
        val report = WeeklyReports.build(entries, events, day("2026-12-26"))
        assertEquals(WeekStats(newMistakes = 2, solved = 1), report.current)
        assertEquals(WeekStats(newMistakes = 2, solved = 0), report.previous)
        assertEquals(day("2026-12-27"), report.weekEnd)
        assertEquals(listOf(WeakTopic("b", 2), WeakTopic("a", 1), WeakTopic("c", 1)), report.weakestTopics)
        assertEquals("Geçen haftadan 1 çözüm fazla, yanlış sayısı aynı", report.headline)
    }

    @Test
    fun firstAndEmptyWeeks() {
        val first = WeeklyReports.build(listOf(entry("1")), emptyList(), day("2026-12-26"))
        assertNull(first.previous)
        assertEquals("İlk haftan: 1 yanlış, 0 çözüm", first.headline)
        val empty = WeeklyReports.build(emptyList(), emptyList(), day("2026-12-26"))
        assertNull(empty.previous)
        assertEquals(emptyList<WeakTopic>(), empty.weakestTopics)
        val later = WeeklyReports.build(listOf(entry("1", "2026-12-01")), emptyList(), day("2026-12-26"))
        assertEquals(WeekStats(0, 0), later.previous)
    }

    @Test
    fun weakestKeepsOnlyThree() {
        val entries = listOf("a", "b", "c", "d").map { entry(it, topic = it) } + entry("e", topic = "d")
        val report = WeeklyReports.build(entries, emptyList(), day("2026-12-26"))
        assertEquals(listOf("d", "a", "b"), report.weakestTopics.map { it.topicId })
    }

    @Test
    fun bookTotalsAndTestsSortedByCount() {
        val entries =
            listOf(
                entry("1", book = "Işık", test = "Test 1"),
                entry("2", book = "IŞIK ", test = "test 2"),
                entry("3", book = "ışık", test = "Test 2"),
                entry("4", book = "ışık"),
                entry("5", book = "Çınar", test = "A"),
                entry("6", book = "  "),
            )
        val stats = BookStats.of(entries)
        assertEquals(listOf("Işık", "Çınar"), stats.map { it.book })
        assertEquals(4, stats.first().total)
        assertEquals(listOf(TestCount("test 2", 2), TestCount("Test 1", 1)), stats.first().tests)
        assertEquals(emptyList<BookStat>(), BookStats.of(emptyList()))
    }

    @Test
    fun equalCountsFollowTurkishOrder() {
        val books = listOf("Zambak", "Çınar", "Defne").map { entry(it, book = it) }
        assertEquals(listOf("Çınar", "Defne", "Zambak"), BookStats.of(books).map { it.book })
    }
}
