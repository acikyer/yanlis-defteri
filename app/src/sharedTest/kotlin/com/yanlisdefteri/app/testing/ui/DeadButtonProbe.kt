package com.yanlisdefteri.app.testing.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.yanlisdefteri.app.testing.catalog.LabelTemplate

/** [open] ekranı her seferinde baştan kurmalıdır; [allowed] etiket kalıbı -> sessiz kalabilme nedenidir. */
class DeadButtonProbe(
    private val rule: ComposeTestRule,
    private val open: () -> Unit,
    private val allowed: Map<String, String> = emptyMap(),
    private val waitMillis: Long = 2_000,
) {
    private data class Target(
        val name: String,
        val ordinal: Int,
    )

    init {
        require(allowed.values.none { it.isBlank() }) { "İzin verilen her sessiz düğme için neden yazılmalı" }
    }

    /** Basılan düğmelerin adlarını döner; sessiz olanların hepsini tek hatada bildirir. */
    fun probe(): List<String> {
        open()
        val targets = targets()
        val problems = ScreenState(rule).use { state -> targets.mapNotNull { problemWith(it, state) } }
        if (problems.isNotEmpty()) {
            throw AssertionError("${problems.size} sessiz düğme:\n" + problems.joinToString("\n"))
        }
        return targets.map { it.name }
    }

    private fun targets(): List<Target> {
        val found = linkedMapOf<Pair<Int, String>, SemanticsNode>()
        ScreenWalker(rule).walk { nodes ->
            nodes.forEach { found.putIfAbsent(it.id to it.displayName, it) }
            false
        }
        val counts = mutableMapOf<String, Int>()
        return found.entries.mapNotNull { (key, node) ->
            val name = key.second
            val ordinal = counts.merge(name, 1, Int::plus) ?: 1
            Target(name, ordinal).takeIf { node.isClickable && node.isEnabled && !isAllowed(name) }
        }
    }

    private fun isAllowed(name: String): Boolean = allowed.keys.any { LabelTemplate(it).matches(name) }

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
        if (hasScrollParent(node)) interaction.performScrollTo()
        rule.waitForIdle()
        if (interaction.fetchSemanticsNode().boundsInRoot.isEmpty) return "ekranda görünmüyor, basılamıyor"
        val before = state.fingerprint()
        interaction.performClick()
        return if (changes(state, before)) null else "basınca hiçbir şey değişmedi"
    }

    private fun hasScrollParent(node: SemanticsNode): Boolean =
        generateSequence(node.parent) { it.parent }.any { it.config.contains(SemanticsActions.ScrollBy) }

    private fun changes(
        state: ScreenState,
        before: String,
    ): Boolean =
        try {
            rule.waitUntil(timeoutMillis = waitMillis) { state.fingerprint() != before }
            true
        } catch (timeout: ComposeTimeoutException) {
            // Süre dolması sessiz düğmenin kendisidir; son bir kez bakılıp sonuç bildirilir.
            checkNotNull(timeout.message)
            state.fingerprint() != before
        }
}
