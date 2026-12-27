package com.yanlisdefteri.app.testing.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput

private val fractions = listOf(0.5f, 0.2f, 0.8f, 0.05f, 0.95f)

// Dokunulamayan bir yüzey ortayı kapatabilir; büyük öğede kenar ortaları da denenir.
private val edges = listOf(0.5f to 0.05f, 0.95f to 0.5f, 0.5f to 0.95f, 0.05f to 0.5f)
private const val LARGE_DP = 96

private class Ordered(
    val node: SemanticsNode,
    val inside: Boolean,
)

/** Sırayla denenecek basışlar: sürgüde değeri öbür uca çekmek, düğmede örtülmeyen noktalar; boşsa nokta yoktur. */
internal fun pressActions(
    interaction: SemanticsNodeInteraction,
    node: SemanticsNode,
    log: (String) -> Unit,
): List<() -> Unit> =
    if (node.isAdjustable) {
        val info = node.config[SemanticsProperties.ProgressBarRangeInfo]
        val start = info.range.start
        val end = info.range.endInclusive
        val value = if (info.current < (start + end) / 2) end else start
        val adjust: () -> Unit = { interaction.performSemanticsAction(SemanticsActions.SetProgress) { it(value) } }
        listOf(adjust)
    } else {
        freePoints(node, log).map { point -> { interaction.performTouchInput { click(point - node.boundsInRoot.topLeft) } } }
    }

/** [target] içinde, içindeki ya da sonra çizilen dokunulabilir öğelerin örtmediği noktalar. */
private fun freePoints(
    target: SemanticsNode,
    log: (String) -> Unit,
): List<Offset> {
    val root = generateSequence(target) { it.parent }.last()
    val drawn = mutableListOf<Ordered>()

    fun visit(
        node: SemanticsNode,
        inside: Boolean,
    ) {
        drawn += Ordered(node, inside)
        node.children.forEach { visit(it, inside || node.id == target.id) }
    }
    visit(root, false)
    // Etkin olmayan iç öğe dokunuşu yutmaz; üste çizilen ise etkin olmasa da engeller.
    val covers =
        drawn
            .drop(drawn.indexOfFirst { it.node.id == target.id } + 1)
            .filter { isInteractive.matches(it.node) && it.node.layoutInfo.isPlaced && (!it.inside || it.node.isEnabled) }
            .map { it.node }
    val bounds = target.boundsInRoot

    fun at(
        x: Float,
        y: Float,
    ) = bounds.topLeft + Offset(bounds.width * x, bounds.height * y)
    val points = fractions.flatMap { y -> fractions.map { x -> at(x, y) } }

    fun freeOf(area: (SemanticsNode) -> Rect): List<Offset> {
        fun isFree(point: Offset) = covers.none { area(it).contains(point) }
        val first = points.firstOrNull(::isFree) ?: return emptyList()
        val large = minOf(bounds.width, bounds.height) > LARGE_DP * target.layoutInfo.density.density
        val others = if (large) edges.map { (x, y) -> at(x, y) }.filter(::isFree) else emptyList()
        return (listOf(first) + others).distinct()
    }
    // Küçük öğenin 48dp'ye büyütülmüş dokunma alanından da kaçılır; yer kalmazsa görünen sınırı yeter.
    val free = freeOf { it.touchBoundsInRoot }.ifEmpty { freeOf { it.boundsInRoot } }
    log(describe(target, drawn.map { it.node }, covers, free))
    return free
}

private fun describe(
    target: SemanticsNode,
    drawn: List<SemanticsNode>,
    covers: List<SemanticsNode>,
    free: List<Offset>,
): String {
    fun of(node: SemanticsNode): String {
        val place = "${node.boundsInRoot} dokunma=${node.touchBoundsInRoot} yerleşik=${node.layoutInfo.isPlaced}"
        return "${node.id} '${node.displayName}' $place"
    }
    val all = drawn.filter { isInteractive.matches(it) }.joinToString { of(it) }
    return "hedef ${of(target)}; örten=${covers.map { it.id }}; boş nokta=$free; çizim sırası: $all"
}
