package com.yanlisdefteri.app.testing.ui

import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performSemanticsAction

/** Kaydırılan ve tembel listeleri sonuna kadar gezerek dokunulabilir öğeleri gösterir. */
internal class ScreenWalker(
    private val rule: ComposeTestRule,
) {
    private class Axis(
        val range: SemanticsPropertyKey<ScrollAxisRange>,
        val vertical: Boolean,
    )

    private val axes =
        listOf(
            Axis(SemanticsProperties.VerticalScrollAxisRange, vertical = true),
            Axis(SemanticsProperties.HorizontalScrollAxisRange, vertical = false),
        )

    private val isScrollContainer =
        SemanticsMatcher("kaydırılabilir") { node ->
            node.config.contains(SemanticsActions.ScrollBy) && !node.config.contains(SemanticsActions.SetText)
        }

    /** [visit] true dönerse gezinti durur ve kaydırma olduğu yerde kalır. */
    fun walk(visit: (List<SemanticsNode>) -> Boolean) {
        rule.waitForIdle()
        val done = mutableSetOf<Int>()
        var stopped = visit(interactive())
        while (!stopped) {
            val container = nodes(isScrollContainer).firstOrNull { it.id !in done } ?: break
            done += container.id
            stopped = axes.any { scrollThrough(container.id, it, visit) }
        }
    }

    private fun interactive(): List<SemanticsNode> = nodes(isInteractive)

    private fun nodes(matcher: SemanticsMatcher): List<SemanticsNode> =
        rule.onAllNodes(matcher).fetchSemanticsNodes(atLeastOneRootRequired = false)

    private fun container(id: Int): SemanticsNode? = nodes(hasId(id)).firstOrNull()

    private fun offset(
        id: Int,
        axis: Axis,
    ): Float? = container(id)?.config?.getOrNull(axis.range)?.value?.invoke()

    private fun scrollThrough(
        id: Int,
        axis: Axis,
        visit: (List<SemanticsNode>) -> Boolean,
    ): Boolean {
        if (offset(id, axis) == null) return false
        scroll(id, axis, -FAR)
        var steps = 0
        var moved = true
        var stopped = false
        while (moved && !stopped) {
            check(steps++ < MAX_STEPS) { "Liste $MAX_STEPS adımda bitmedi; sonsuz liste olabilir" }
            stopped = visit(interactive())
            moved = !stopped && step(id, axis)
        }
        if (!stopped) scroll(id, axis, -FAR)
        return stopped
    }

    /** Bir sayfaya yakın ilerler; liste sondaysa false döner. */
    private fun step(
        id: Int,
        axis: Axis,
    ): Boolean {
        val size = container(id)?.size ?: return false
        val before = offset(id, axis)
        scroll(id, axis, (if (axis.vertical) size.height else size.width) * STEP)
        return offset(id, axis) != before
    }

    private fun scroll(
        id: Int,
        axis: Axis,
        distance: Float,
    ) {
        rule.onNode(hasId(id)).performSemanticsAction(SemanticsActions.ScrollBy) { action ->
            val handled = if (axis.vertical) action(0f, distance) else action(distance, 0f)
            check(handled) { "Liste kaydırılamadı" }
        }
        rule.waitForIdle()
    }

    private companion object {
        const val FAR = 1_000_000f
        const val STEP = 0.7f
        const val MAX_STEPS = 200
    }
}
