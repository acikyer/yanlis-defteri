package com.yanlisdefteri.app.report

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.weeklyReport
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReportTextsTest {
    private val resources = ApplicationProvider.getApplicationContext<Context>().resources

    private fun sentence(
        mistakes: Int,
        solved: Int,
        previous: WeekCounts? = WeekCounts(10, 5),
        weeksAgo: Int = 0,
    ) = summarySentence(resources, weeklyReport(newMistakes = mistakes, solved = solved, previous = previous), weeksAgo)

    @Test
    fun bothCountsChanged() {
        assertEquals("Geçen haftadan 4 yanlış az, 3 çözüm fazla", sentence(14, 9, WeekCounts(18, 6)))
        assertEquals("Geçen haftadan 2 yanlış fazla, 1 çözüm fazla", sentence(12, 6))
        assertEquals("Geçen haftadan 2 yanlış az, 1 çözüm az", sentence(8, 4))
        assertEquals("Geçen haftadan 2 yanlış fazla, 1 çözüm az", sentence(12, 4))
    }

    @Test
    fun oneOrNoCountChanged() {
        assertEquals("Geçen haftadan 3 çözüm fazla, yanlış sayısı aynı", sentence(10, 8))
        assertEquals("Geçen haftadan 3 çözüm az, yanlış sayısı aynı", sentence(10, 2))
        assertEquals("Geçen haftadan 4 yanlış az, çözüm sayısı aynı", sentence(6, 5))
        assertEquals("Geçen haftadan 4 yanlış fazla, çözüm sayısı aynı", sentence(14, 5))
        assertEquals("Geçen haftayla aynı: 10 yanlış, 5 çözüm", sentence(10, 5))
    }

    @Test
    fun noPreviousWeekOrNothingThisWeek() {
        assertEquals("Bu hafta 14 yanlış ekledin, tekrarda 9 soru çözdün", sentence(14, 9, previous = null))
        assertEquals("Bu hafta yeni yanlış da tekrarda çözülen soru da yok", sentence(0, 0, previous = null))
        assertEquals("Bu hafta yeni yanlış da tekrarda çözülen soru da yok", sentence(0, 0))
        assertEquals("Geçen haftadan 10 yanlış az, 5 çözüm az", sentence(0, 1, WeekCounts(10, 6)))
    }

    @Test
    fun olderReportsDoNotSayThisWeek() {
        assertEquals("Önceki haftadan 4 yanlış az, 3 çözüm fazla", sentence(14, 9, WeekCounts(18, 6), weeksAgo = 3))
        assertEquals("Önceki haftayla aynı: 10 yanlış, 5 çözüm", sentence(10, 5, weeksAgo = 1))
        assertEquals("O hafta 2 yanlış ekledin, tekrarda 0 soru çözdün", sentence(2, 0, previous = null, weeksAgo = 2))
        assertEquals("Bu karne" to "Önceki hafta", comparisonLabels(resources, 2))
        assertEquals("Bu hafta" to "Geçen hafta", comparisonLabels(resources, 0))
    }

    @Test
    fun relativeLabels() {
        assertEquals("Bu hafta", relativeWeekLabel(resources, 0))
        assertEquals("Geçen hafta", relativeWeekLabel(resources, 1))
        assertEquals("5 hafta önce", relativeWeekLabel(resources, 5))
    }
}
