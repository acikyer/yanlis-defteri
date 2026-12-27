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
    private val unwalked: SemanticsMatcher? = null,
    private val fromStart: Boolean = false,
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
    private var rewound: (Int) -> Unit = {}

    /** [walk] gibidir; düğmeleri değişmeyen yerleriyle verir, yeri hiç bulunamayanların adlarını döner. */
    fun walkSpots(visit: (List<Spot>) -> Boolean): List<String> {
        places = WalkPlaces()
        val seen = linkedMapOf<Int, Seen>()
        val spotted = mutableSetOf<Int>()
        val lists = mutableSetOf<Int>()
        // İlk başa sarmada atılan öğeler yeni kimlikle yeniden kurulur; eski kimliğin yeri hiç bulunamaz.
        rewound = { list ->
            if (lists.add(list)) seen.entries.removeAll { list in it.value.lists && !rule.isShown(it.key) }
        }
        walk { nodes ->
            val spots = places.spot(nodes)
            nodes.forEach { seen[it.id] = Seen(it.displayName, it.scrollingAncestors()) }
            spots.forEach { spotted += it.node.id }
            visit(spots)
        }
        rewound = {}
        return seen.filterKeys { it !in spotted }.values.map { it.name }
    }

    /** [visit] true dönerse gezinti durur ve kaydırma olduğu yerde kalır. */
    fun walk(visit: (List<SemanticsNode>) -> Boolean) {
        rule.waitForIdle()
        if (!visit(rule.interactive())) walkContainers(null, mutableSetOf(), visit)
    }

    private fun walkContainers(
        parent: Int?,
        done: MutableSet<Int>,
        visit: (List<SemanticsNode>) -> Boolean,
    ): Boolean {
        while (true) {
            val next =
                rule.nodes(isScrollContainer).firstOrNull { isPending(it, parent, done) && unwalked?.matches(it) != true }
                    ?: return false
            done += next.id
            // Yarım görünen iç liste gezilmeden önce bütün olarak ekrana getirilir.
            if (parent != null) rule.scrollIntoView(next.id)
            if (axes.any { scrollThrough(next.id, it, done, visit) }) return true
        }
    }

    private fun scrollThrough(
        id: Int,
        axis: Axis,
        done: MutableSet<Int>,
        visit: (List<SemanticsNode>) -> Boolean,
    ): Boolean {
        var moved = rule.offset(id, axis.range) != null
        if (moved) {
            toStart(id, axis)
            rewound(id)
        }
        var steps = 0
        var stopped = false
        while (moved && !stopped) {
            check(steps++ < MAX_STEPS) { "Liste $MAX_STEPS adımda bitmedi; sonsuz liste olabilir" }
            val before = rule.offset(id, axis.range)
            stopped = visit(rule.interactive()) || walkContainers(id, done, visit)
            // Gezinti sırasında liste kaydıysa yeni görünenler adım atmadan okunur.
            moved = !stopped && rule.container(id) != null && (rule.offset(id, axis.range) != before || step(id, axis))
        }
        if (!stopped && rule.offset(id, axis.range) != null) stopped = rewind(id, axis, visit)
        return stopped
    }

    // Başa sarınca iç listenin öğeleri yeniden kurulur; dış sayfa ilerlemeden görünür yerde okunmalıdır.
    private fun rewind(
        id: Int,
        axis: Axis,
        visit: (List<SemanticsNode>) -> Boolean,
    ): Boolean {
        toStart(id, axis)
        if (rule.container(id)?.scrollParent == null) return false
        rule.scrollIntoView(id)
        return visit(rule.interactive())
    }

    /** Yarım sayfa ilerler; liste sondaysa false döner. */
    private fun step(
        id: Int,
        axis: Axis,
    ): Boolean {
        val size = rule.container(id)?.size ?: return false
        val before = rule.offset(id, axis.range)
        val shown = rule.contents(id)
        scroll(id, axis, (if (axis.vertical) size.height else size.width) * STEP)
        // Aralık bildirmeyen listenin ilerlediği içeriğinden anlaşılır.
        return rule.offset(id, axis.range) != before || (!reports(id, axis) && rule.contents(id) != shown)
    }

    // Aralığı hep sıfır bildiren listede başa sarmak içeriği bilinmeyen kadar geriye götürür.
    private fun toStart(
        id: Int,
        axis: Axis,
    ) {
        if (fromStart || reports(id, axis)) jumpToStart(id, axis) else places.atStart(id)
    }

    // Baştan öteye kaydırmanın artığı alt sayfayı ekran dışına sürükler; tembel liste sıraya atlar.
    private fun jumpToStart(
        id: Int,
        axis: Axis,
    ) {
        val list = rule.container(id)
        // Pencere dışındaki listede atlanmaz: yeniden kullanılan düğüm kimliği gizli adaşı örter.
        if (list?.config?.getOrNull(SemanticsActions.ScrollToIndex) == null || !list.isInDialog()) return scroll(id, axis, -FAR)
        rule.onNode(hasId(id)).performSemanticsAction(SemanticsActions.ScrollToIndex) { action -> action(0) }
        rule.waitForIdle()
        places.atStart(id)
    }

    private fun reports(
        id: Int,
        axis: Axis,
    ): Boolean = rule.container(id)?.config?.getOrNull(axis.range)?.reportsMovement() == true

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

private class Seen(
    val name: String,
    val lists: Set<Int>,
)

private fun SemanticsNode.isInDialog(): Boolean =
    generateSequence(parent) { it.parent }.any { SemanticsProperties.IsDialog in it.config }

private fun SemanticsNode.scrollingAncestors(): Set<Int> {
    val ancestors = generateSequence(scrollParent) { it.scrollParent }
    return ancestors.map { it.id }.toSet()
}

private fun ComposeTestRule.nodes(matcher: SemanticsMatcher): List<SemanticsNode> =
    onAllNodes(matcher).fetchSemanticsNodes(atLeastOneRootRequired = false)

private fun ComposeTestRule.interactive(): List<SemanticsNode> = nodes(isInteractive).filter { it.layoutInfo.isPlaced }

private fun ComposeTestRule.container(id: Int): SemanticsNode? = nodes(hasId(id)).firstOrNull()

private fun ComposeTestRule.isShown(id: Int): Boolean = container(id)?.layoutInfo?.isPlaced == true

private fun ComposeTestRule.contents(id: Int): List<Pair<Int, Offset>> {
    val pending = ArrayDeque(container(id)?.children.orEmpty())
    return buildList {
        while (pending.isNotEmpty()) {
            val node = pending.removeFirst()
            add(node.id to node.positionInRoot)
            pending.addAll(node.children)
        }
    }
}

private fun ScrollAxisRange.reportsMovement(): Boolean = maxValue() > 0 || value() > 0

private fun ComposeTestRule.offset(
    id: Int,
    range: SemanticsPropertyKey<ScrollAxisRange>,
): Float? = container(id)?.config?.getOrNull(range)?.value?.invoke()

private fun isPending(
    node: SemanticsNode,
    parent: Int?,
    done: Set<Int>,
): Boolean {
    if (node.id in done || !node.layoutInfo.isPlaced) return false
    return node.scrollParent?.id == parent && (parent == null || !node.boundsInRoot.isEmpty)
}
