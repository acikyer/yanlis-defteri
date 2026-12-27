package com.yanlisdefteri.app.catalog

import com.yanlisdefteri.app.testing.catalog.CatalogRow
import java.io.File

private const val RESUME_SOURCE = """. "$(dirname "$0")/release-resume.sh\""""

/** İş akışlarındaki `# Covers: KOD, KOD` satırları; yalnız `ci.yml` o iş akışını çağırıyorsa sayılır. */
object WorkflowCoverage {
    private val marker = Regex("^# Covers:(.*)$")
    private val code = Regex("[A-Z]+-\\d+")
    private val emulatorCodes = setOf("AKIS-31", "AKIS-33")
    private val resumeCodes = setOf("AKIS-05", "AKIS-30")
    private val emulatorCall = Regex("^[^#]*\\bbash \\.github/scripts/release-emulator\\.sh(\\s|$)")

    fun scan(workflows: File): Map<String, List<String>> {
        val ci = File(workflows, "ci.yml").readLines()
        val found = mutableMapOf<String, MutableList<String>>()
        workflows
            .listFiles { file -> file.extension == "yml" }
            .orEmpty()
            .sortedBy { it.name }
            .filter { called(ci, it.name) }
            .forEach { file ->
                codesIn(file)
                    .filter { runs(file, it) }
                    .forEach { found.getOrPut(it) { mutableListOf() }.add(file.name) }
            }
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

    // Yayın betiklerinin kanıtladığı kod, çağrı zinciri kopunca sayılmaz.
    private fun runs(
        workflow: File,
        used: String,
    ): Boolean {
        val script = File(workflow.parentFile.parentFile, "scripts/release-emulator.sh")
        val called = { workflow.readLines().any { emulatorCall.containsMatchIn(it) } }
        val sourced = { script.readLines().any { it.trim() == RESUME_SOURCE } }
        return when (used) {
            in emulatorCodes -> called()
            in resumeCodes -> called() && sourced()
            else -> true
        }
    }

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
