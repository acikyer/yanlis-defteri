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
                targets.mapNotNull { problemWith(it, watcher) }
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
    ): String? {
        val node = reopen(target)
        val fault =
            when {
                node == null -> "ekran yeniden açılınca bulunamadı"
                node.boundsInRoot.isEmpty -> "ekranda görünmüyor, basılamıyor"
                else -> press(target, node, watcher)
            }
        return fault?.let { "- '${target.name}' (${target.ordinal}.): $it" }
    }

    private fun reopen(target: Target): SemanticsNode? {
        open()
        val node = find(target) ?: return null
        rule.scrollIntoView(node.id)
        rule.waitForIdle()
        return rule.onNode(hasId(node.id)).fetchSemanticsNode()
    }

    private fun press(
        target: Target,
        node: SemanticsNode,
        watcher: ScreenWatcher,
    ): String? {
        val restless = watcher.restlessKeys()
        val action = pressAction(rule.onNode(hasId(node.id)), node)
        return when {
            restless == null -> "ekran durağan değil: dokunmadan öğe ekleniyor, siliniyor ya da pencere değişiyor"
            action == null -> "üstü kapalı: başka dokunulabilir öğe örtüyor"
            else -> reactionFault(target, node, watcher, watcher.reactionTo(action, restless))
        }
    }

    private fun reactionFault(
        target: Target,
        node: SemanticsNode,
        watcher: ScreenWatcher,
        reaction: ScreenWatcher.Reaction?,
    ): String? =
        when {
            reaction == null && node.isAdjustable -> "değeri değiştirilince hiçbir şey değişmedi"
            reaction == null -> "basınca hiçbir şey değişmedi"
            happensUntouched(target, watcher, reaction) -> "basınca hiçbir şey değişmedi: aynı değişiklik dokunmadan da oluyor"
            else -> null
        }

    // Ekran yeniden açılıp en az aynı süre dokunmadan izlenir; arka plan değişikliği tepki sayılmasın.
    private fun happensUntouched(
        target: Target,
        watcher: ScreenWatcher,
        reaction: ScreenWatcher.Reaction,
    ): Boolean {
        val node = reopen(target)
        check(node != null && !node.boundsInRoot.isEmpty) { "'${target.name}' denetim için yeniden bulunamadı" }
        return watcher.appearsUntouched(reaction)
    }
}
