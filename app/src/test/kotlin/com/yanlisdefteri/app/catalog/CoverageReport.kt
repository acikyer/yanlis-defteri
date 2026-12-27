package com.yanlisdefteri.app.catalog

import com.yanlisdefteri.app.testing.catalog.CatalogRow

/** Özet en üstte durur; CI yalnız [DETAIL_HEADING] öncesini iş özetine yazar. */
object CoverageReport {
    const val DETAIL_HEADING = "## Ayrıntı"

    fun render(
        rows: List<CatalogRow>,
        covered: Map<String, List<String>>,
    ): String =
        buildString {
            val sections = rows.groupBy { it.section }
            val total = rows.count { it.code in covered }
            appendLine("# Test kapsamı")
            appendLine()
            appendLine("Toplam: $total / ${rows.size} kod testli, ${rows.size - total} testsiz.")
            appendLine()
            appendLine("| Bölüm | Testli | Testsiz | Toplam |")
            appendLine("|---|---|---|---|")
            sections.forEach { (name, list) ->
                val count = list.count { it.code in covered }
                appendLine("| $name | $count | ${list.size - count} | ${list.size} |")
            }
            appendLine()
            appendLine(DETAIL_HEADING)
            sections.forEach { (name, list) -> appendSection(name, list, covered) }
        }

    private fun StringBuilder.appendSection(
        name: String,
        rows: List<CatalogRow>,
        covered: Map<String, List<String>>,
    ) {
        appendLine()
        appendLine("### $name")
        rows.forEach { row ->
            val files = covered[row.code]
            val state = if (files == null) "testsiz" else "testli (${files.distinct().joinToString()})"
            appendLine("- ${row.code} ${row.label}: $state")
        }
    }
}
