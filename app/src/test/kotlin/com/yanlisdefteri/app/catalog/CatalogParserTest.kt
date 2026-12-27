package com.yanlisdefteri.app.catalog

import com.yanlisdefteri.app.testing.catalog.CatalogParser
import com.yanlisdefteri.app.testing.catalog.CatalogRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogParserTest {
    private val header = listOf("## Bölüm", "", "| Kod | Etiket | Sonuç |", "|---|---|---|")

    private fun table(vararg rows: String) = (header + rows).joinToString("\n")

    private fun errorOf(markdown: String): String =
        assertThrows(IllegalArgumentException::class.java) { CatalogParser.parse(markdown) }.message.orEmpty()

    @Test
    fun rowsCarryTheirSectionHeading() {
        val second = "# İkinci\n\n| Kod | Akış | Sonuç |\n|---|---|---|\n| CD-02 | Aç | Açılır |"
        val markdown = table("| AB-01 | Geri | Döner |") + "\n\n" + second

        val rows = CatalogParser.parse(markdown)

        assertEquals(
            listOf(CatalogRow("Bölüm", "AB-01", "Geri", "Döner"), CatalogRow("İkinci", "CD-02", "Aç", "Açılır")),
            rows,
        )
    }

    @Test
    fun emptyCellIsRejected() {
        assertTrue(errorOf(table("| AB-01 |  | Döner |")).contains("boş hücre"))
    }

    @Test
    fun wrongCellCountIsRejected() {
        assertTrue(errorOf(table("| AB-01 | Geri |")).contains("3 hücre"))
    }

    @Test
    fun unterminatedRowIsRejected() {
        assertTrue(errorOf(table("| AB-01 | Geri | Döner")).contains("3 hücre"))
    }

    @Test
    fun duplicateCodeIsRejected() {
        val message = errorOf(table("| AB-01 | Geri | Döner |", "| AB-01 | Aç | Açılır |"))

        assertTrue(message.contains("birden çok kez geçiyor: AB-01"))
    }

    @Test
    fun invalidCodeIsRejected() {
        assertTrue(errorOf(table("| ab1 | Geri | Döner |")).contains("geçersiz kod"))
    }

    @Test
    fun rowWithoutLeadingPipeIsNotSilentlyDropped() {
        assertTrue(errorOf(table("AB-02 | Geri | Döner |")).contains("'|' ile başlamıyor"))
    }

    @Test
    fun tableWithoutSeparatorOrHeaderIsRejected() {
        assertTrue(errorOf("## B\n| Kod | Etiket | Sonuç |").contains("ayraç satırı yok"))
        assertTrue(errorOf("## B\n| AB-01 | Geri | Döner |\n| AB-02 | Aç | Açılır |").contains("'Kod' ile başlamalı"))
    }

    @Test
    fun allProblemsAreReportedTogether() {
        val message = errorOf(table("| AB-01 |  | Döner |", "| x | Aç | Açılır |"))

        assertTrue(message.contains("boş hücre") && message.contains("geçersiz kod"))
    }
}
