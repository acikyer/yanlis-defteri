package com.yanlisdefteri.app.catalog

import com.yanlisdefteri.app.testing.catalog.CatalogFiles
import com.yanlisdefteri.app.testing.catalog.CatalogParser
import com.yanlisdefteri.app.testing.catalog.CatalogRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CatalogTest {
    private val root = CatalogFiles.repoRoot()
    private val documents = listOf(CatalogFiles.BUTTONS, CatalogFiles.FLOWS).map { File(root, "docs/test/$it").readText() }

    private val rows: List<CatalogRow> by lazy { documents.flatMap(CatalogParser::parse) }
    private val covered: Map<String, List<String>> by lazy {
        val tests = CoverageScanner.scan(listOf("androidTest", "sharedTest", "test").map { File(root, "app/src/$it") })
        WorkflowCoverage.merge(tests, WorkflowCoverage.scan(File(root, ".github/workflows")))
    }

    @Test
    fun everyTableRowIsParsed() {
        documents.forEach { document ->
            val lines = document.lines().map { it.trim() }
            val codeLines = lines.filter { Regex("\\|\\s*[A-Z]+-\\d+\\s*\\|.*").matches(it) }

            assertTrue(codeLines.isNotEmpty())
            assertEquals(codeLines.size, CatalogParser.parse(document).size)
        }
    }

    @Test
    fun codesAreUniqueAcrossBothLists() {
        val duplicates = rows.groupBy { it.code }.filterValues { it.size > 1 }.keys

        assertEquals(emptySet<String>(), duplicates)
    }

    @Test
    fun coveredCodesExist() {
        val unknown = WorkflowCoverage.unknown(covered, rows)

        assertEquals("Listede olmayan kod kullanılmış", emptyMap<String, List<String>>(), unknown)
    }

    @Test
    fun coverageReportIsWrittenAndStrictModeRequiresEveryCode() {
        val report = File(root, "app/build/reports/catalog/coverage.md")
        check(report.parentFile?.isDirectory == true || report.parentFile?.mkdirs() == true) { "Rapor klasörü açılamadı" }
        report.writeText(CoverageReport.render(rows, covered))

        if (CatalogStrict.parse(System.getProperty("catalogStrict"))) {
            val missing = rows.filter { it.code !in covered }.map { it.code }
            assertTrue("Testsiz ${missing.size} kod: ${missing.joinToString()}", missing.isEmpty())
        }
    }
}
