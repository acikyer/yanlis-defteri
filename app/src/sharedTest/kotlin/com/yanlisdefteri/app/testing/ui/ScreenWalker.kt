package com.yanlisdefteri.app.testing.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performSemanticsAction

/** Kaydırılan ve tembel listeleri (iç içe olanlar dahil) sonuna kadar gezerek dokunulabilir öğeleri gösterir. */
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

    private var places = WalkPlaces()

    /** [walk] gibidir; düğmeleri yeniden kurulsalar da değişmeyen yerleriyle verir. */
    fun walkSpots(visit: (List<Spot>) -> Boolean) {
        places = WalkPlaces()
        walk { visit(places.spot(it)) }
    }

    /** [visit] true dönerse gezinti durur ve kaydırma olduğu yerde kalır. */
    fun walk(visit: (List<SemanticsNode>) -> Boolean) {
        rule.waitForIdle()
        if (!visit(interactive())) walkContainers(null, mutableSetOf(), visit)
    }

    private fun walkContainers(
        parent: Int?,
        done: MutableSet<Int>,
        visit: (List<SemanticsNode>) -> Boolean,
    ): Boolean {
        while (true) {
            val next = rule.nodes(isScrollContainer).firstOrNull { isPending(it, parent, done) } ?: return false
            done += next.id
            // Yarım görünen iç liste gezilmeden önce bütün olarak ekrana getirilir.
            if (parent != null) rule.scrollIntoView(next.id)
            if (axes.any { scrollThrough(next.id, it, done, visit) }) return true
        }
    }

    private fun interactive(): List<SemanticsNode> = rule.nodes(isInteractive).filter { it.layoutInfo.isPlaced }

    private fun container(id: Int): SemanticsNode? = rule.nodes(hasId(id)).firstOrNull()

    private fun offset(
        id: Int,
        axis: Axis,
    ): Float? = container(id)?.config?.getOrNull(axis.range)?.value?.invoke()

    private fun scrollThrough(
        id: Int,
        axis: Axis,
        done: MutableSet<Int>,
        visit: (List<SemanticsNode>) -> Boolean,
    ): Boolean {
        var moved = offset(id, axis) != null
        if (moved) scroll(id, axis, -FAR)
        var steps = 0
        var stopped = false
        while (moved && !stopped) {
            check(steps++ < MAX_STEPS) { "Liste $MAX_STEPS adımda bitmedi; sonsuz liste olabilir" }
            val before = offset(id, axis)
            stopped = visit(interactive()) || walkContainers(id, done, visit)
            // Gezinti sırasında liste kaydıysa yeni görünenler adım atmadan okunur.
            moved = !stopped && container(id) != null && (offset(id, axis) != before || step(id, axis))
        }
        if (!stopped && offset(id, axis) != null) stopped = rewind(id, axis, visit)
        return stopped
    }

    // Başa sarınca iç listenin öğeleri yeniden kurulur; dış sayfa ilerlemeden görünür yerde okunmalıdır.
    private fun rewind(
        id: Int,
        axis: Axis,
        visit: (List<SemanticsNode>) -> Boolean,
    ): Boolean {
        scroll(id, axis, -FAR)
        if (container(id)?.scrollParent == null) return false
        rule.scrollIntoView(id)
        return visit(interactive())
    }

    /** Yarım sayfa ilerler; liste sondaysa false döner. */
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
        val along = if (axis.vertical) Offset(0f, distance) else Offset(distance, 0f)
        if (distance > 0) places.asked(id, along)
        rule.onNode(hasId(id)).performSemanticsAction(SemanticsActions.ScrollBy) { action ->
            val handled = if (axis.vertical) action(0f, distance) else action(distance, 0f)
            check(handled) { "Liste kaydırılamadı" }
        }
        rule.waitForIdle()
        if (distance == -FAR) places.atStart(id)
    }

    private companion object {
        const val FAR = 1_000_000f
        const val STEP = 0.5f
        const val MAX_STEPS = 200
    }
}

private fun ComposeTestRule.nodes(matcher: SemanticsMatcher): List<SemanticsNode> =
    onAllNodes(matcher).fetchSemanticsNodes(atLeastOneRootRequired = false)

private fun isPending(
    node: SemanticsNode,
    parent: Int?,
    done: Set<Int>,
): Boolean {
    if (node.id in done || !node.layoutInfo.isPlaced) return false
    return node.scrollParent?.id == parent && (parent == null || !node.boundsInRoot.isEmpty)
}
