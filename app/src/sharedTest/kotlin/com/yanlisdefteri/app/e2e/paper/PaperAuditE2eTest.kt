package com.yanlisdefteri.app.e2e.paper

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

private fun codes(
    prefix: String,
    numbers: IntRange,
) = numbers.map { "$prefix-%02d".format(it) }

@RunWith(AndroidJUnit4::class)
class PaperAuditE2eTest : PaperE2eTest() {
    private fun audit(
        sections: List<String>,
        expected: List<String>,
        values: Map<String, Set<String>> = emptyMap(),
        fragments: Set<String> = emptySet(),
    ) {
        val matched = ScreenAuditor(compose, sections, expected, values, fragments).audit().matched.map { it.code }

        assertEquals("Beklenen satırlar", emptyList<String>(), expected - matched.toSet())
    }

    @Test
    fun paperSettings() {
        openPaper()
        openSettings()

        audit(listOf("Kâğıt ayarları"), codes("AYK", 1..10), fragments = setOf("AYK-02"))
    }

    @Test
    fun preview() {
        openPaper()
        awaitNewPdf { click("Önizle") }

        audit(listOf("Önizleme ve gönderme"), codes("ONI", 1..6))
    }
}
