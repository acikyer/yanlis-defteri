package com.yanlisdefteri.app.e2e

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

private fun codes(
    prefix: String,
    numbers: IntRange,
) = numbers.map { "$prefix-%02d".format(it) }

/** Her ekranda listede olmayan, adsız, küçük ya da ekran dışı öğe aranır. */
@RunWith(AndroidJUnit4::class)
open class ScreenAuditE2eTest : AppE2eTest() {
    private val titles get() = app.entries.map(::name).toSet()

    private fun audit(
        sections: List<String>,
        expected: List<String>,
        fragments: Set<String> = emptySet(),
        values: Map<String, Set<String>> = emptyMap(),
    ) {
        val matched = ScreenAuditor(compose, sections, expected, values, fragments).audit().matched.map { it.code }

        assertEquals("Beklenen satırlar", emptyList<String>(), expected - matched.toSet())
    }

    @Test
    fun home() {
        val base = app.entries.first()
        runBlocking { app.reset(app.entries + List(2) { base.copy(id = 100 + it, askTeacher = false) }) }
        launchHome()
        waitText("Üçgenler konusunda bu ay 3. yanlış")

        audit(
            listOf("Ana ekran", "Ortak alt menü"),
            expected = listOf("ANA-01", "ANA-02", "ANA-03", "ANA-04") + codes("ANA", 6..9) + codes("GEZ", 1..5),
            fragments = codes("ANA", 6..9).toSet(),
            values = mapOf("konu" to titles),
        )
    }

    // Geniş kartın ekran okuyucu adı listeyle uyuşmadığı için sık liste denetlenir.
    @Test
    fun notebook() {
        launchNotebook()
        click("Sık liste")
        click("Matematik 3")
        waitText("3 soru gösteriliyor, toplam 6")
        select(app.entries.first())
        waitText("1 soru seçili")

        audit(
            listOf("Defter", "Ortak alt menü"),
            expected = codes("DEF", 1..14) + codes("GEZ", 1..5),
            fragments = setOf("DEF-06"),
            values = mapOf("ders" to subjectValues, "soru" to titles),
        )
    }

    private fun filterValues() =
        mapOf(
            "ders" to subjectValues,
            "tarih aralığı" to setOf("Bu hafta", "Bu ay", "Hepsi"),
            "hata nedeni" to reasonValues,
        )

    @Test
    fun filter() {
        launchNotebook()
        tap("Süz")
        waitText("6 soruyu göster")

        audit(listOf("Süzme"), codes("SUZ", 1..10), fragments = codes("SUZ", 4..6).toSet(), values = filterValues())
    }

    @Test
    fun search() {
        launchNotebook()
        tap("Ara")
        waitDescription("Defterde ara")
        compose.onNode(hasSetTextAction()).performTextInput("matematik")
        waitText("3 soru bulundu. Ders, konu, kitap, test ve hata nedeninde arar.")

        audit(listOf("Arama"), codes("ARA", 1..3), fragments = setOf("ARA-03"), values = mapOf("soru" to titles))
    }

    @Test
    fun bulkTagging() {
        launchNotebook()
        click("Sık liste")
        select(app.entries[0])
        waitText("1 soru seçili")
        click("Etiketle")
        scrollClick("Fen")

        audit(
            listOf("Toplu etiketleme"),
            expected = codes("TOP", 1..7),
            fragments = setOf("TOP-03", "TOP-04", "TOP-07"),
            values = mapOf("ders" to subjectValues, "hata nedeni" to reasonValues),
        )
    }

    @Test
    fun teacherList() {
        launchNotebook()
        tap("Öğretmene sor listesi")
        waitText("2 soru bekliyor")
        compose.onAllNodesWithText("Soruldu").onFirst().performClick()
        waitText("Geri al")

        audit(listOf("Öğretmene sor"), codes("OGR", 1..5), fragments = setOf("OGR-02"), values = mapOf("soru" to titles))
    }
}
