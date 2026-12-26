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

private class Ordered(
    val node: SemanticsNode,
    val inside: Boolean,
)

/** Sürgüde değeri öbür uca çeker, düğmede örtülmeyen bir noktaya dokunur; öyle nokta yoksa null. */
internal fun pressAction(
    interaction: SemanticsNodeInteraction,
    node: SemanticsNode,
): (() -> Unit)? =
    if (node.isAdjustable) {
        val info = node.config[SemanticsProperties.ProgressBarRangeInfo]
        val start = info.range.start
        val end = info.range.endInclusive
        val value = if (info.current < (start + end) / 2) end else start
        val adjust: () -> Unit = { interaction.performSemanticsAction(SemanticsActions.SetProgress) { it(value) } }
        adjust
    } else {
        freePoint(node)?.let { point -> { interaction.performTouchInput { click(point - node.boundsInRoot.topLeft) } } }
    }

/** [target] içinde, içindeki ya da sonra çizilen dokunulabilir öğelerin örtmediği bir nokta; yoksa null. */
private fun freePoint(target: SemanticsNode): Offset? {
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
    val points =
        fractions.flatMap { y -> fractions.map { x -> bounds.topLeft + Offset(bounds.width * x, bounds.height * y) } }

    fun freeOf(area: (SemanticsNode) -> Rect) = points.firstOrNull { point -> covers.none { area(it).contains(point) } }
    // Küçük öğenin 48dp'ye büyütülmüş dokunma alanından da kaçılır; yer kalmazsa görünen sınırı yeter.
    return freeOf { it.touchBoundsInRoot } ?: freeOf { it.boundsInRoot }
}
