package com.yanlisdefteri.app.e2e.paper

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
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
open class PaperAuditE2eTest : PaperE2eTest() {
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
    fun paper() {
        openPaper(app.entries.take(3))
        val expected = codes("KAG", 1..6) + codes("KAG", 8..10) + codes("GEZ", 1..5)

        // KAG-05 ile GEZ-03 aynı adı taşır; denetçi tek koda eşlediği için iki düğme ayrıca sayılır.
        compose.onAllNodes(hasText("Soru ekle") or hasContentDescription("Soru ekle")).assertCountEquals(2)
        ScreenAuditor(
            compose,
            listOf("A4 hazırlama", "Ortak alt menü"),
            expected,
            mapOf("soru" to app.entries.map(::name).toSet()),
            setOf("KAG-06"),
        ).audit()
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
