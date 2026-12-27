package com.yanlisdefteri.app.ui.results

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class ResultsTextsTest {
    private val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources

    @Test
    fun reviewSentenceFollowsCounts() {
        val cases =
            mapOf(
                (0 to 0) to "Defterdeki soru henüz hiç tekrar edilmedi.",
                (1 to 1) to "Defterdeki soru 1 kez tekrar edildi, onda çözülemedi.",
                (1 to 0) to "Defterdeki soru 1 kez tekrar edildi, onda çözüldü.",
                (2 to 2) to "Defterdeki soru 2 kez tekrar edildi, ikisinde de çözülemedi.",
                (2 to 0) to "Defterdeki soru 2 kez tekrar edildi, ikisinde de çözüldü.",
                (5 to 5) to "Defterdeki soru 5 kez tekrar edildi, hepsinde çözülemedi.",
                (5 to 0) to "Defterdeki soru 5 kez tekrar edildi, hepsinde çözüldü.",
                (5 to 3) to "Defterdeki soru 5 kez tekrar edildi, 3 tanesinde çözülemedi.",
            )

        cases.forEach { (counts, sentence) ->
            assertEquals(sentence, reviewText(resources, counts.first, counts.second))
        }
    }

    @Test
    fun addedDateUsesMonthSuffixAndYearWhenNeeded() {
        val today = LocalDate.of(2026, 12, 26)

        assertEquals("Bugün eklenmiş", addedText(resources, today, today))
        assertEquals("3 Eylül’de eklenmiş", addedText(resources, LocalDate.of(2026, 9, 3), today))
        assertEquals("12 Aralık 2025 tarihinde eklenmiş", addedText(resources, LocalDate.of(2025, 12, 12), today))
        assertEquals("12 Aralık 2025", dayText(resources, LocalDate.of(2025, 12, 12), today))
    }
}
