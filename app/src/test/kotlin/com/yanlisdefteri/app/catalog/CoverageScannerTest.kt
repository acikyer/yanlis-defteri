package com.yanlisdefteri.app.catalog

import com.yanlisdefteri.app.testing.catalog.CatalogRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverageScannerTest {
    private val covers = "@" + "Covers"

    @Test
    fun codesAreReadFromSingleAndMultiLineUsages() {
        val source = "$covers(\"AB-01\")\nfun a() = Unit\n$covers(\n    \"CD-02\",\n    \"EF-03\",\n)\nclass B"

        assertEquals(listOf("AB-01", "CD-02", "EF-03"), CoverageScanner.codesIn(source, "a.kt"))
    }

    @Test
    fun commentedUsagesDoNotCount() {
        val source = "// $covers(\"AB-01\")\n/* $covers(\"AB-02\") */\nfun a() = Unit"

        assertEquals(emptyList<String>(), CoverageScanner.codesIn(source, "a.kt"))
    }

    @Test
    fun usageWithoutLiteralIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { CoverageScanner.codesIn("$covers(CODE)", "a.kt") }
    }

    @Test
    fun reportSeparatesCoveredAndUncovered() {
        val rows = listOf(CatalogRow("Bölüm", "AB-01", "Geri", "x"), CatalogRow("Bölüm", "AB-02", "Aç", "x"))

        val report = CoverageReport.render(rows, mapOf("AB-01" to listOf("a.kt")))

        assertTrue(report.contains("Toplam: 1 / 2 kod testli, 1 testsiz."))
        assertTrue(report.contains("| Bölüm | 1 | 1 | 2 |"))
        assertTrue(report.contains("- AB-01 Geri: testli (a.kt)"))
        assertTrue(report.contains("- AB-02 Aç: testsiz"))
    }
}
