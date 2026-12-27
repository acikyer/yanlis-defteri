package com.yanlisdefteri.app.testing.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize

/**
 * Kaydırma alanından yalnız tek yönde büyük öğe: her parçası kaydırılarak görülmeli
 * ve bir konumda en az [minDp] x [minDp] dokunulabilmelidir.
 */
internal class ScrollReach(
    private val minDp: Float,
) {
    private val spans = mutableListOf<Pair<Float, Float>>()
    private var length = 0
    private var tappable = false

    var isOversized = false
        private set

    val isComplete: Boolean
        get() = tappable && coversLength()

    fun observe(node: SemanticsNode) {
        val scrolls = generateSequence(node.scrollParent) { it.scrollParent }.map { it.size }.toList()
        if (scrolls.isEmpty()) return
        var root = node
        while (true) root = root.parent ?: break
        val views = scrolls + root.size
        val tall = node.size.height > views.minOf(IntSize::height)
        val wide = node.size.width > views.minOf(IntSize::width)
        if (tall != wide) collect(node, root, tall)
    }

    private fun collect(
        node: SemanticsNode,
        root: SemanticsNode,
        tall: Boolean,
    ) {
        isOversized = true
        val visible = node.boundsInRoot.intersect(Rect(Offset.Zero, root.size.toSize())).translate(-node.positionInRoot)
        val across = if (tall) visible.width >= node.size.width - 1 else visible.height >= node.size.height - 1
        if (!visible.isEmpty && across) add(node, visible, tall)
    }

    private fun add(
        node: SemanticsNode,
        visible: Rect,
        tall: Boolean,
    ) {
        length = if (tall) node.size.height else node.size.width
        spans += if (tall) visible.top to visible.bottom else visible.left to visible.right
        val min = minDp * node.layoutInfo.density.density - 1
        tappable = tappable || (visible.width >= min && visible.height >= min)
    }

    private fun coversLength(): Boolean {
        var reached = 0f
        spans.sortedBy { it.first }.forEach { (start, end) -> if (start <= reached + 1) reached = maxOf(reached, end) }
        return reached >= length - 1
    }
}
