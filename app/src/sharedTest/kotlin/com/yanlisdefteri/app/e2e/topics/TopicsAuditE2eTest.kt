package com.yanlisdefteri.app.e2e.topics

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.e2e.AppE2eTest
import com.yanlisdefteri.app.testing.samples.SampleNotebook
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import com.yanlisdefteri.core.curriculum.CurriculumParser
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

private fun codes(
    prefix: String,
    last: Int,
) = (1..last).map { "$prefix-%02d".format(it) }

@RunWith(AndroidJUnit4::class)
open class TopicsAuditE2eTest : AppE2eTest() {
    private val topics
        get() =
            CurriculumParser
                .bundled()
                .subjects
                .flatMap { subject -> subject.units.flatMap { unit -> unit.topics.map { it.name } } }
                .toSet()

    private fun audit(
        sections: List<String>,
        expected: List<String>,
        fragments: Set<String>,
    ) {
        val values =
            mapOf(
                "ders" to Subject.entries.map { it.shortName }.toSet(),
                "konu" to topics,
                "kitap" to SampleNotebook.books.toSet(),
            )
        val matched = ScreenAuditor(compose, sections, expected, values, fragments).audit().matched.map { it.code }

        assertEquals("Beklenen satırlar", emptyList<String>(), expected - matched.toSet())
    }

    private fun openTopics() {
        launchHome()
        tab("Konular")
        waitText("3 ve üstü")
    }

    @Test
    fun topicMap() {
        openTopics()

        audit(listOf("Konu haritası", "Ortak alt menü"), codes("KON", 4) + codes("GEZ", 5), setOf("KON-04"))
    }

    @Test
    fun ranking() {
        openTopics()
        tap("Liste olarak gör")
        waitText("Yanlış konular")

        audit(listOf("Yanlış konular"), codes("YAN", 2), setOf("YAN-02"))
    }

    @Test
    fun books() {
        val base = app.entries.first()
        runBlocking { app.reset(List(7) { base.copy(id = it + 1, test = it + 1, askTeacher = false) }) }
        openTopics()
        compose.onNode(hasText("Kitaplar") and isSelectable()).performClick()
        waitText("7 testin hepsini göster")

        // "Konular" sekmesi (KTP-01) alt menüyle aynı adı taşır; TopicsE2eTest doğrular.
        val expected = codes("KTP", 4).drop(1) + "KON-02" + codes("GEZ", 5)
        audit(listOf("Kitaplar", "Konu haritası", "Ortak alt menü"), expected, setOf("KTP-02", "KTP-03"))
    }
}
