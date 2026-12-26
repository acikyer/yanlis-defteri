package com.yanlisdefteri.app.report

import com.yanlisdefteri.app.testing.weeklyReport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class ReportDatesTest {
    private fun range(
        monday: LocalDate,
        withYear: Boolean = true,
    ) = weekRange(monday, monday.plusDays(6), withYear)

    @Test
    fun rangeNamesMonthAndYearOnceWhenShared() {
        assertEquals("21–27 Aralık 2026", range(LocalDate.of(2026, 12, 21)))
        assertEquals("21–27 Aralık", range(LocalDate.of(2026, 12, 21), withYear = false))
    }

    @Test
    fun rangeAcrossMonthsAndYears() {
        assertEquals("30 Kasım–6 Aralık 2026", range(LocalDate.of(2026, 11, 30)))
        assertEquals("30 Kasım–6 Aralık", range(LocalDate.of(2026, 11, 30), withYear = false))
        assertEquals("28 Aralık 2026–3 Ocak 2027", range(LocalDate.of(2026, 12, 28)))
        assertEquals("28 Aralık 2026–3 Ocak 2027", range(LocalDate.of(2026, 12, 28), withYear = false))
    }

    @Test
    fun weeksRunFromMondayToSunday() {
        val monday = LocalDate.of(2026, 12, 21)
        assertEquals(monday, mondayOf(monday))
        assertEquals(monday, mondayOf(LocalDate.of(2026, 12, 27)))
        assertEquals(0, weeksAgo(monday, LocalDate.of(2026, 12, 27)))
        assertEquals(1, weeksAgo(monday, LocalDate.of(2026, 12, 28)))
        assertEquals(2, weeksAgo(monday, LocalDate.of(2027, 1, 4)))
        assertEquals(0, weeksAgo(monday.plusWeeks(1), monday))
    }

    @Test
    fun reportRejectsOtherWeekStartsAndTooManyTopics() {
        assertThrows(IllegalArgumentException::class.java) { weeklyReport(LocalDate.of(2026, 12, 22)) }
        assertThrows(IllegalArgumentException::class.java) { weeklyReport(topics = List(4) { TopicCount("Konu", 1) }) }
        assertEquals(LocalDate.of(2026, 12, 27), weeklyReport().weekEnd)
    }

    @Test
    fun fileNameCarriesTheMonday() {
        assertEquals("haftalik-karne-2026-12-21.pdf", reportFileName(weeklyReport()))
    }
}
