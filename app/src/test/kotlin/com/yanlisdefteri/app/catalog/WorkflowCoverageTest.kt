package com.yanlisdefteri.app.catalog

import com.yanlisdefteri.app.testing.catalog.CatalogRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

private const val CALL = "jobs:\n  release:\n    uses: ./.github/workflows/monkey.yml\n"

private const val MARKER = "# Covers: AKIS-05, AKIS-30, AKIS-31, AKIS-33\n"
private const val EMULATOR_CALL = "          script: bash .github/scripts/release-emulator.sh v1.apk v2.apk out\n"
private const val SOURCE = """. "$(dirname "$0")/release-resume.sh\""""

class WorkflowCoverageTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val rows = listOf(CatalogRow("Akışlar", "AKIS-31", "Güncelleme", "Ayar durur"))

    private fun workflows(
        ci: String,
        monkey: String,
        call: String = EMULATOR_CALL,
        script: String = SOURCE,
    ): File {
        val root = folder.newFolder("workflows")
        File(root, "ci.yml").writeText(ci)
        File(root, "monkey.yml").writeText(monkey + call)
        File(folder.newFolder("scripts"), "release-emulator.sh").writeText(script)
        return root
    }

    @Test
    fun releaseScriptCodesCountWhenTheChainIsIntact() {
        val covered = WorkflowCoverage.scan(workflows(CALL, MARKER))

        assertEquals(setOf("AKIS-05", "AKIS-30", "AKIS-31", "AKIS-33"), covered.keys)
    }

    @Test
    fun releaseScriptCodesAreLostWhenTheWorkflowDropsTheScript() {
        val root = workflows(CALL, MARKER, call = "# $EMULATOR_CALL")

        assertEquals(emptySet<String>(), WorkflowCoverage.scan(root).keys)
    }

    @Test
    fun resumeCodesAreLostWhenTheScriptStopsSourcingThem() {
        val root = workflows(CALL, MARKER, script = "# $SOURCE")

        assertEquals(setOf("AKIS-31", "AKIS-33"), WorkflowCoverage.scan(root).keys)
    }

    @Test
    fun markerCountsWhileCiCallsTheWorkflow() {
        val covered = WorkflowCoverage.scan(workflows(CALL, "# Covers: AKIS-31\n"))

        assertEquals(mapOf("AKIS-31" to listOf("monkey.yml")), covered)
    }

    @Test
    fun markerIsIgnoredWhenCiDoesNotCallTheWorkflow() {
        val ci = "jobs:\n  release:\n    # uses: ./.github/workflows/monkey.yml\n    runs-on: ubuntu-latest\n"

        assertEquals(emptyMap<String, List<String>>(), WorkflowCoverage.scan(workflows(ci, "# Covers: AKIS-31\n")))
    }

    @Test
    fun unknownCodeInAMarkerIsReported() {
        val covered = WorkflowCoverage.scan(workflows(CALL, "# Covers: AKIS-31, AKIS-99\n"))

        assertEquals(mapOf("AKIS-99" to listOf("monkey.yml")), WorkflowCoverage.unknown(covered, rows))
    }

    @Test
    fun malformedMarkerFails() {
        val root = workflows(CALL, "# Covers: AKIS-31 AKIS-33\n")

        assertThrows(IllegalArgumentException::class.java) { WorkflowCoverage.scan(root) }
    }
}
