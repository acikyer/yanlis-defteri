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
        val source =
            "@Test $covers(\"AB-01\")\nfun a() = Unit\n" +
                "$covers(\n    \"CD-02\",\n    \"EF-03\",\n)\nclass B { @Test fun b() {} }"

        assertEquals(listOf("AB-01", "CD-02", "EF-03"), CoverageScanner.codesIn(source, "a.kt"))
    }

    @Test
    fun commentedUsagesDoNotCount() {
        val source = "// $covers(\"AB-01\")\n/* $covers(\"AB-02\") */\nfun a() = Unit"

        assertEquals(emptyList<String>(), CoverageScanner.codesIn(source, "a.kt"))
    }

    private fun codes(source: String) = CoverageScanner.codesIn(source.replace("COVERS", covers), "a.kt")

    @Test
    fun ignoredTestsAndClassesDoNotCount() {
        val source =
            "class A { @Test @Ignore COVERS(\"AB-01\") fun a() {} }\n" +
                "@Ignore(\"neden\") COVERS(\"AB-02\") class B { @Test COVERS(\"AB-03\") fun b() {} }"

        assertEquals(emptyList<String>(), codes(source))
    }

    @Test
    fun helpersAndClassesWithoutTestsDoNotCount() {
        val source =
            "class A { COVERS(\"AB-01\") private fun helper() {} @Test fun a() {} }\n" +
                "COVERS(\"AB-02\") class B { fun helper() {} }\n" +
                "COVERS(\"AB-03\") class C(val x: Int)\nfun top() { }\n" +
                "COVERS(\"AB-04\") class D { @Ignore @Test fun d() {} }"

        assertEquals(emptyList<String>(), codes(source))
    }

    @Test
    fun trailingAndNestedCommentsDoNotCount() {
        val source = "class A { val x = 1 // COVERS(\"AB-01\")\n/* /* */ @Test COVERS(\"AB-02\") fun a() {} */ }"

        assertEquals(emptyList<String>(), codes(source))
    }

    @Test
    fun commentMarksAndBracesInsideStringsDoNotHideTests() {
        val source =
            "class A {\n val type = \"image/*\"\n" +
                " @Test COVERS(\"AB-01\") fun a() { val s = \"} // ${'$'}{\"{\"}\" ; val c = '{' }\n" +
                " @Test\n COVERS(\"AB-02\")\n fun `b c`() { run { return@run } }\n val end = \"*/\"\n}"

        assertEquals(listOf("AB-01", "AB-02"), codes(source))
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
