package com.yanlisdefteri.app.testing.ui

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.yanlisdefteri.app.testing.catalog.LabelTemplate

/** [open] ekranı her seferinde baştan kurar; [allowed] etiket kalıbı -> sessiz kalabilme nedenidir. */
class DeadButtonProbe(
    private val rule: ComposeTestRule,
    private val open: () -> Unit,
    private val allowed: Map<String, String> = emptyMap(),
    values: Map<String, Set<String>> = emptyMap(),
    private val allowEmpty: Boolean = false,
    private val waitMillis: Long = 2_000,
) {
    private data class Target(
        val name: String,
        val ordinal: Int,
    )

    private val templates = allowed.keys.map { LabelTemplate(it, values) }

    init {
        require(allowed.values.none { it.isBlank() }) { "İzin verilen her sessiz düğme için neden yazılmalı" }
        val unbound = templates.filter { it.unboundPlaceholders.isNotEmpty() }.map { it.template }
        require(unbound.isEmpty()) { "İzin kalıbındaki yer tutuculara değer verilmeli: $unbound" }
    }

    /** Basılan düğmelerin adlarını döner; sessiz olanların hepsini tek hatada bildirir. */
    fun probe(): List<String> {
        open()
        val candidates = candidates()
        requireUsable(candidates)
        val targets = candidates.filterNot { target -> templates.any { it.matches(target.name) } }
        val problems = ScreenState(rule).use { state -> targets.mapNotNull { problemWith(it, state) } }
        if (problems.isNotEmpty()) {
            throw AssertionError("${problems.size} sessiz düğme:\n" + problems.joinToString("\n"))
        }
        return targets.map { it.name }
    }

    private fun requireUsable(candidates: List<Target>) {
        val unused = templates.filter { template -> candidates.none { template.matches(it.name) } }.map { it.template }
        val fault =
            when {
                candidates.isEmpty() && !allowEmpty -> "Basılacak düğme yok: ekran boş ya da hâlâ yükleniyor"
                unused.isNotEmpty() -> "Hiçbir düğmeye uymayan izin kalıbı: $unused"
                else -> return
            }
        throw AssertionError(fault)
    }

    private fun candidates(): List<Target> {
        val found = linkedMapOf<Pair<Int, String>, SemanticsNode>()
        ScreenWalker(rule).walk { nodes ->
            nodes.forEach { found.putIfAbsent(it.id to it.displayName, it) }
            false
        }
        val counts = mutableMapOf<String, Int>()
        return found.entries.mapNotNull { (key, node) ->
            val name = key.second
            val ordinal = counts.merge(name, 1, Int::plus) ?: 1
            Target(name, ordinal).takeIf { node.isClickable && node.isEnabled }
        }
    }

    private fun find(target: Target): SemanticsNode? {
        val found = linkedSetOf<Pair<Int, String>>()
        var result: SemanticsNode? = null
        ScreenWalker(rule).walk { nodes ->
            nodes.forEach { node ->
                val name = node.displayName
                if (found.add(node.id to name) && name == target.name && found.count { it.second == name } == target.ordinal) {
                    result = node
                }
            }
            result != null
        }
        return result
    }

    private fun problemWith(
        target: Target,
        state: ScreenState,
    ): String? {
        open()
        val node = find(target)
        val fault = if (node == null) "ekran yeniden açılınca bulunamadı" else press(node, state)
        return fault?.let { "- '${target.name}' (${target.ordinal}.): $it" }
    }

    private fun press(
        node: SemanticsNode,
        state: ScreenState,
    ): String? {
        val interaction = rule.onNode(hasId(node.id))
        if (node.scrollParent != null) interaction.performScrollTo()
        rule.waitForIdle()
        val visible = !interaction.fetchSemanticsNode().boundsInRoot.isEmpty
        val restless = if (visible) restlessKeys(state) else null
        return when {
            !visible -> "ekranda görünmüyor, basılamıyor"
            restless == null -> "ekran durağan değil: dokunmadan öğe ekleniyor, siliniyor ya da pencere değişiyor"
            reacts(interaction, state, restless) -> null
            else -> "basınca hiçbir şey değişmedi"
        }
    }

    private fun reacts(
        interaction: SemanticsNodeInteraction,
        state: ScreenState,
        ignored: Set<String>,
    ): Boolean {
        val before = state.snapshot()
        interaction.performClick()
        return watch {
            val now = state.snapshot()
            now.keys != before.keys || now.any { (key, value) -> key !in ignored && before[key] != value }
        }
    }

    /** Dokunmadan kendiliğinden değişen öğeler; ekranın yapısı da değişiyorsa null. */
    private fun restlessKeys(state: ScreenState): Set<String>? {
        val first = state.snapshot()
        val restless = mutableSetOf<String>()
        val unstable =
            watch {
                val now = state.snapshot()
                restless += now.keys.filter { now[it] != first[it] }
                now.keys != first.keys || restless.any { !it.startsWith(NODE) }
            }
        return restless.takeUnless { unstable }
    }

    // İki gözlem aynı sanal ve gerçek süreyi kapsasın diye saat burada ilerletilir.
    private fun watch(done: () -> Boolean): Boolean {
        val start = System.nanoTime()
        var advanced = 0L
        while (true) {
            rule.waitForIdle()
            if (done()) return true
            if (advanced >= waitMillis && (System.nanoTime() - start) / NANOS_PER_MILLI >= waitMillis) return false
            if (advanced < waitMillis) {
                rule.mainClock.advanceTimeBy(CLOCK_STEP)
                advanced += CLOCK_STEP
            }
            Thread.sleep(PAUSE)
        }
    }

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000
        const val CLOCK_STEP = 100L
        const val PAUSE = 10L
    }
}
