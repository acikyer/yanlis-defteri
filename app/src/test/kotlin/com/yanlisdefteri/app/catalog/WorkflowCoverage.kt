package com.yanlisdefteri.app.catalog

import com.yanlisdefteri.app.testing.catalog.CatalogRow
import java.io.File

/** İş akışlarındaki `# Covers: KOD, KOD` satırları; yalnız `ci.yml` o iş akışını çağırıyorsa sayılır. */
object WorkflowCoverage {
    private val marker = Regex("^# Covers:(.*)$")
    private val code = Regex("[A-Z]+-\\d+")

    fun scan(workflows: File): Map<String, List<String>> {
        val ci = File(workflows, "ci.yml").readLines()
        val found = mutableMapOf<String, MutableList<String>>()
        workflows
            .listFiles { file -> file.extension == "yml" }
            .orEmpty()
            .sortedBy { it.name }
            .filter { called(ci, it.name) }
            .forEach { file -> codesIn(file).forEach { found.getOrPut(it) { mutableListOf() }.add(file.name) } }
        return found
    }

    fun merge(
        first: Map<String, List<String>>,
        second: Map<String, List<String>>,
    ): Map<String, List<String>> = (first.keys + second.keys).associateWith { first[it].orEmpty() + second[it].orEmpty() }

    fun unknown(
        covered: Map<String, List<String>>,
        rows: List<CatalogRow>,
    ): Map<String, List<String>> = covered.filterKeys { used -> rows.none { it.code == used } }

    // Yorum satırındaki `uses:` çağrı sayılmaz.
    private fun called(
        ci: List<String>,
        name: String,
    ): Boolean = ci.any { it.trim() == "uses: ./.github/workflows/$name" }

    private fun codesIn(file: File): List<String> =
        file
            .readLines()
            .mapNotNull { marker.find(it.trim())?.groupValues?.get(1) }
            .flatMap { list ->
                val codes = list.split(',').map { it.trim() }
                require(codes.all(code::matches)) { "${file.name}: Covers satırı 'KOD, KOD' biçiminde olmalı: '$list'" }
                codes
            }
}
