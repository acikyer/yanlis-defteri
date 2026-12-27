package com.yanlisdefteri.app.e2e.review

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import com.yanlisdefteri.core.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

private fun codes(
    prefix: String,
    last: Int,
) = (1..last).map { "$prefix-%02d".format(it) }

@RunWith(AndroidJUnit4::class)
open class ReviewAuditE2eTest : ReviewE2eTest() {
    private fun audit(
        section: String,
        expected: List<String>,
        values: Map<String, Set<String>> = emptyMap(),
    ) {
        val matched = ScreenAuditor(compose, listOf(section), expected, values).audit().matched.map { it.code }

        assertEquals("Beklenen satırlar", emptyList<String>(), expected - matched.toSet())
    }

    private fun openCardWithSolution() {
        val samples = load(dueSamples(1, 1))
        addSolution(samples.first())
        openCards()
        waitDescription("Soru görseli")
    }

    @Test
    fun cardFront() {
        openCardWithSolution()

        audit("Kart modu", codes("KAR", 4))
    }

    @Test
    fun cardBack() {
        openCardWithSolution()
        click("Çözüm fotoğrafı")
        waitDescription("Çözüm görseli")

        audit("Kartın arkası", codes("ARK", 4))
    }

    @Test
    fun examSetup() {
        launchHome()
        scrollClick("Süreli deneme")
        waitText("Defterde 3 var")

        audit("Süreli deneme kurma", codes("DEK", 5), mapOf("ders" to Subject.entries.map { it.shortName }.toSet()))
    }

    @Test
    fun examSolving() {
        launchHome()
        scrollClick("Süreli deneme")
        click("Denemeyi başlat")
        waitDescription("1. sorunun fotoğrafı")

        audit("Süreli deneme", codes("DEN", 4))
    }

    @Test
    fun examMarking() {
        launchHome()
        scrollClick("Süreli deneme")
        click("Denemeyi başlat")
        click("Bitir")
        click("Denemeyi bitir")
        waitText("Sonucu kaydet")

        audit("Deneme sonrası işaretleme", codes("ISR", 3))
    }

    @Test
    fun examFinishConfirmation() {
        launchHome()
        scrollClick("Süreli deneme")
        click("Denemeyi başlat")
        click("Bitir")
        waitText("Denemeyi bitir")

        audit("Süreli deneme", listOf("DEN-05", "DEN-06"))
    }

    @Test
    fun examLeaveConfirmation() {
        launchHome()
        scrollClick("Süreli deneme")
        click("Denemeyi başlat")
        waitDescription("1. sorunun fotoğrafı")
        systemBack()
        waitText("Kaydetmeden çık")

        audit("Süreli deneme", listOf("DEN-06", "DEN-07"))
    }

    @Test
    fun examMarkingLeaveConfirmation() {
        launchHome()
        scrollClick("Süreli deneme")
        click("Denemeyi başlat")
        click("Bitir")
        click("Denemeyi bitir")
        waitText("Sonucu kaydet")
        systemBack()
        waitText("Denemeden çıkılsın mı?")

        audit("Deneme sonrası işaretleme", listOf("ISR-04", "ISR-05"))
    }
}
