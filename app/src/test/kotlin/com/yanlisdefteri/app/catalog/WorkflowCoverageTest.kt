package com.yanlisdefteri.app.catalog

import com.yanlisdefteri.app.testing.catalog.CatalogRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

private const val CALL = "jobs:\n  release:\n    uses: ./.github/workflows/monkey.yml\n"

class WorkflowCoverageTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val rows = listOf(CatalogRow("Akışlar", "AKIS-31", "Güncelleme", "Ayar durur"))

    private fun workflows(
        ci: String,
        monkey: String,
    ): File {
        folder.newFile("ci.yml").writeText(ci)
        folder.newFile("monkey.yml").writeText(monkey)
        return folder.root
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
