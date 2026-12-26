package com.yanlisdefteri.app.testing.ui

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.junit4.ComposeTestRule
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
        val problems =
            ScreenState(rule).use { state ->
                val watcher = ScreenWatcher(rule, state, waitMillis)
                targets.mapNotNull { problemWith(it, watcher, state) }
            }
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
            Target(name, ordinal).takeIf { (node.isClickable || node.isAdjustable) && node.isEnabled }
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
        watcher: ScreenWatcher,
        state: ScreenState,
    ): String? {
        val press = PressTrial(rule, watcher, target.name) { reopen(target, state) }
        var fault: String? = null
        var point = 0
        do {
            var trial = press.run(point, wholeWindow = false)
            // İlk değişiklik arka planınkiyse asıl tepki sonra gelebilir.
            if (trial.explained) trial = press.run(point, wholeWindow = true)
            if (trial.fault == null) return null
            fault = if (trial.silent) fault ?: trial.fault else trial.fault
            point++
        } while (trial.silent && point < trial.points)
        return "- '${target.name}' (${target.ordinal}.): $fault"
    }

    private fun reopen(
        target: Target,
        state: ScreenState,
    ): Opened? {
        open()
        val node = find(target) ?: return null
        rule.scrollIntoView(node.id)
        rule.waitForIdle()
        return Opened(rule.onNode(hasId(node.id)).fetchSemanticsNode(), state.snapshot())
    }
}
