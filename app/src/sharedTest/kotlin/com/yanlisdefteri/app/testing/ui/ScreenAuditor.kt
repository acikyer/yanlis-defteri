package com.yanlisdefteri.app.testing.ui

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.junit4.ComposeTestRule
import com.yanlisdefteri.app.testing.catalog.CatalogFiles
import com.yanlisdefteri.app.testing.catalog.CatalogRow
import com.yanlisdefteri.app.testing.catalog.LabelMatcher
import kotlin.math.roundToInt

/** [matched] ekranda bulunan, [unseen] bu durumda görünmeyen liste satırlarıdır. */
data class AuditResult(
    val matched: List<CatalogRow>,
    val unseen: List<CatalogRow>,
)

/** [values], düğme listesindeki `{ders}` gibi yer tutucuların alabileceği değerlerdir. */
class ScreenAuditor(
    private val rule: ComposeTestRule,
    private val sections: List<String>,
    private val values: Map<String, Set<String>> = emptyMap(),
    private val catalog: List<CatalogRow> = CatalogFiles.buttons(),
) {
    private class Seen(
        val name: String,
        val labels: List<String>,
        val position: String,
    ) {
        var width = 0f
        var height = 0f
        var shown = false

        fun observe(node: SemanticsNode) {
            val (nodeWidth, nodeHeight) = node.targetSizeDp()
            width = maxOf(width, nodeWidth)
            height = maxOf(height, nodeHeight)
            shown = shown || node.isShown()
        }
    }

    fun audit(): AuditResult {
        val missing = sections.filter { name -> catalog.none { it.section == name } }
        require(sections.isNotEmpty() && missing.isEmpty()) { "Listede olmayan bölüm: $missing" }
        val matcher = LabelMatcher(catalog.filter { it.section in sections }, values)
        val problems = mutableListOf<String>()
        val matched = mutableListOf<CatalogRow>()
        collect().forEach { element ->
            val row = matcher.bestOf(element.labels)
            if (row != null) matched += row
            problems += problemsOf(element, row)
        }
        if (problems.isNotEmpty()) {
            val title = "Ekran denetimi ${sections.joinToString(" + ")}: ${problems.size} sorun"
            throw AssertionError(title + "\n" + problems.joinToString("\n"))
        }
        return AuditResult(matched.distinct(), matcher.unseen(matched))
    }

    private fun collect(): Collection<Seen> {
        val seen = linkedMapOf<Pair<Int, List<String>>, Seen>()
        ScreenWalker(rule).walk { nodes ->
            nodes.forEach { node ->
                val labels = node.labels()
                seen
                    .getOrPut(node.id to labels) {
                        val bounds = node.boundsInRoot
                        Seen(node.displayName, labels, "x=${bounds.left.roundToInt()} y=${bounds.top.roundToInt()}")
                    }.observe(node)
            }
            false
        }
        return seen.values
    }

    private fun problemsOf(
        element: Seen,
        row: CatalogRow?,
    ): List<String> =
        buildList {
            val name = "'${element.name}' (${element.position})"
            if (element.labels.isEmpty()) {
                add("- Etiketsiz öğe: $name")
            } else if (row == null) {
                add("- Listede yok: $name")
            }
            if (!element.shown) {
                add("- Ekran dışında ya da boyutu sıfır: $name")
            } else if (minOf(element.width, element.height) < MIN_TARGET_DP - TOLERANCE_DP) {
                add("- Dokunma alanı 48dp altında: $name ${element.width.roundToInt()}x${element.height.roundToInt()}dp")
            }
        }

    private companion object {
        const val MIN_TARGET_DP = 48f
        const val TOLERANCE_DP = 0.5f
    }
}
