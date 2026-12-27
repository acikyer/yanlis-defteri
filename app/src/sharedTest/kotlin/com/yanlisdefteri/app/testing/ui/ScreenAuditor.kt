package com.yanlisdefteri.app.testing.ui

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.testing.catalog.CatalogFiles
import com.yanlisdefteri.app.testing.catalog.CatalogRow
import com.yanlisdefteri.app.testing.catalog.LabelMatcher
import kotlin.math.roundToInt
import androidx.compose.material3.R as MaterialR
import androidx.compose.ui.R as ComposeR

// Material'ın kendi denetimleri cihaz dilinde adlanır; listeye yazılamaz.
private val systemStrings =
    listOf(
        ComposeR.string.close_sheet,
        MaterialR.string.m3c_bottom_sheet_dismiss_description,
        MaterialR.string.m3c_bottom_sheet_drag_handle_description,
        MaterialR.string.m3c_date_picker_switch_to_input_mode,
        MaterialR.string.m3c_date_picker_switch_to_calendar_mode,
    )

/** [matched] ekranda bulunan, [unseen] bu durumda görünmeyen liste satırlarıdır. */
data class AuditResult(
    val matched: List<CatalogRow>,
    val unseen: List<CatalogRow>,
)

private const val MIN_TARGET_DP = 48f

// [unwalked] yıllar süren takvim gibi listedir; kaydırılmadan yalnız görünen haliyle denetlenir.
class ScreenAuditor(
    private val rule: ComposeTestRule,
    private val sections: List<String>,
    private val expected: List<String>,
    private val values: Map<String, Set<String>> = emptyMap(),
    private val fragmentCodes: Set<String> = emptySet(),
    private val catalog: List<CatalogRow> = CatalogFiles.buttons(),
    private val unwalked: SemanticsMatcher? = null,
) {
    private val systemNames by lazy {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        systemStrings.mapTo(mutableSetOf(), context::getString)
    }

    private class Findings {
        val matched = mutableListOf<CatalogRow>()
        val lasting = linkedMapOf<String, List<String>>()
        var offScreen = emptyList<Seen>()
    }

    private class Seen(
        val name: String,
        val labels: List<String>,
        val position: String,
    ) {
        var width = 0f
        var height = 0f
        var shown = false
        val isOversized get() = reach.isOversized
        private val reach = ScrollReach(MIN_TARGET_DP)

        fun observe(
            node: SemanticsNode,
            system: Boolean,
        ) {
            // Material kendi denetiminin dokunma alanını görselinden büyük tutar; onda yalnız dokunuş sınırı ölçülür.
            val (nodeWidth, nodeHeight) = if (system) node.touchSizeDp() else node.targetSizeDp()
            width = maxOf(width, nodeWidth)
            height = maxOf(height, nodeHeight)
            reach.observe(node)
            shown = shown || node.isShown() || reach.isComplete
        }
    }

    fun audit(): AuditResult {
        val rows = sectionRows()
        val matcher = LabelMatcher(rows, values)
        val findings = Findings()
        var passes = 0
        // Gezinirken yeniden kurulan öğenin eski kimliği hiç görünmemiş kalır; son geçiş bunu ayırır.
        do {
            inspect(collect(fromStart = passes > 0), matcher, findings)
        } while (findings.offScreen.isNotEmpty() && ++passes < MAX_PASSES)
        val offScreen = unreached(findings.offScreen).map { "- Ekran dışında ya da boyutu sıfır: '${it.name}' (${it.position})" }
        val problems = (findings.lasting.values.flatten() + offScreen).toMutableList()
        val matched = findings.matched
        val unseen = matcher.unseen(matched)
        problems += unseen.filter { it.code in expected }.map { "- Beklenen görülmedi: ${it.code} '${it.label}'" }
        if (problems.isNotEmpty()) {
            val title = "Ekran denetimi ${sections.joinToString(" + ")}: ${problems.size} sorun"
            throw AssertionError(title + "\n" + problems.joinToString("\n"))
        }
        return AuditResult(matched.distinct(), unseen)
    }

    private fun inspect(
        elements: Collection<Seen>,
        matcher: LabelMatcher,
        findings: Findings,
    ) {
        val found =
            elements.flatMap { element ->
                val row = matcher.bestOf(element.labels, fragmentCodes)
                if (row != null) findings.matched += row
                problemsOf(element, row).map { it to it.replace(" (${element.position})", "") }
            }
        // Aynı sorun her geçişte yinelenmez; bir geçişte en çok görüldüğü sayıda bildirilir.
        found.groupBy({ it.second }, { it.first }).forEach { (key, messages) ->
            if (messages.size > findings.lasting[key].orEmpty().size) findings.lasting[key] = messages
        }
        findings.offScreen = elements.filterNot { it.shown }
    }

    // Öğeyi görünür yere getirmek listeyi atlatır; büyük öğenin parçaları atlamasız bir gezintiyle toplanır.
    private fun unreached(offScreen: List<Seen>): List<Seen> {
        val (large, small) = offScreen.partition { it.isOversized }
        if (large.isEmpty()) return offScreen
        val swept = collect(fromStart = true, bring = false)
        val seen = swept.map { it.labels }.toSet()
        val names = large.map { it.labels }.toSet()
        // Adaşlar ada göre değil gezintideki kendi kimliğiyle yargılanır; görünen biri diğerini örtmez.
        val missed = swept.filter { !it.shown && it.isOversized && it.labels in names }
        return small + large.filterNot { it.labels in seen } + missed
    }

    private fun sectionRows(): List<CatalogRow> {
        val missing = sections.filter { name -> catalog.none { it.section == name } }
        require(sections.isNotEmpty() && missing.isEmpty()) { "Listede olmayan bölüm: $missing" }
        val rows = catalog.filter { it.section in sections }
        val codes = rows.mapTo(mutableSetOf()) { it.code }
        val unknown = (expected + fragmentCodes).filter { it !in codes }
        require(unknown.isEmpty()) { "Bu bölümlerde olmayan kod: $unknown" }
        return rows
    }

    private fun collect(
        fromStart: Boolean,
        bring: Boolean = true,
    ): Collection<Seen> {
        val seen = linkedMapOf<Pair<Int, List<String>>, Seen>()
        // Görsel sonradan yüklenince öğenin adı değişir; yeni adıyla bir kez daha görünür yere getirilir.
        val brought = mutableSetOf<Pair<Int, List<String>>>()

        fun observe(node: SemanticsNode): Seen {
            val labels = node.labels()
            return seen
                .getOrPut(node.id to labels) {
                    val bounds = node.boundsInRoot
                    Seen(node.displayName, labels, "x=${bounds.left.roundToInt()} y=${bounds.top.roundToInt()}")
                }.also { it.observe(node, system = it.name in systemNames) }
        }
        ScreenWalker(rule, unwalked, fromStart).walk { nodes ->
            // Adımlar arasına denk gelen öğe, ekran dışı sayılmadan önce görünür yere kaydırılır.
            val hidden = nodes.filter { !observe(it).shown && it.scrollParent != null && it.size.width > 0 && it.size.height > 0 }
            hidden.filter { bring && brought.add(it.id to it.labels()) }.forEach { bringIntoView(it.id)?.let(::observe) }
            false
        }
        return seen.filterNot { (key, element) -> !element.shown && seen.hasShownAs(key) }.values
    }

    private fun Map<Pair<Int, List<String>>, Seen>.hasShownAs(key: Pair<Int, List<String>>) =
        any { (other, element) -> other.first == key.first && element.shown && other.second.containsAll(key.second) }

    private fun bringIntoView(id: Int): SemanticsNode? {
        val present = rule.onAllNodes(hasId(id))

        fun fetch() = present.fetchSemanticsNodes(atLeastOneRootRequired = false).firstOrNull()
        if (fetch() == null) return null
        // Kaydırma öğeyi yeniden kurdurursa performScrollTo hata verir; yenisi sonraki adımda görülür.
        try {
            rule.scrollIntoView(id)
        } catch (gone: AssertionError) {
            if (fetch() != null) throw gone
        }
        return fetch()
    }

    private fun problemsOf(
        element: Seen,
        row: CatalogRow?,
    ): List<String> =
        buildList {
            val name = "'${element.name}' (${element.position})"
            if (element.labels.isEmpty()) {
                add("- Etiketsiz öğe: $name")
            } else if (row == null && element.name !in systemNames) {
                add("- Listede yok: $name")
            }
            if (element.shown && minOf(element.width, element.height) < MIN_TARGET_DP - TOLERANCE_DP) {
                add("- Dokunma alanı 48dp altında: $name ${element.width.roundToInt()}x${element.height.roundToInt()}dp")
            }
        }

    private companion object {
        const val TOLERANCE_DP = 0.5f
        const val MAX_PASSES = 3
    }
}
