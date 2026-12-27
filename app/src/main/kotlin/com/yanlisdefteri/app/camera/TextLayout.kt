package com.yanlisdefteri.app.camera

import kotlin.math.hypot
import kotlin.math.roundToInt

private const val MIN_LINE_INK = 4
private const val LINE_FRACTION = 0.06f
private const val MIN_LINE_HEIGHT = 2
private const val BLOCK_GAP = 2.0f
private const val MIN_BLOCK_GAP = 6
private const val MIN_BLOCK_INK = 60
private const val SINGLE_LINE_PITCH = 1.6f
private const val PADDING = 6f

private class TextLine(
    val start: Int,
    val end: Int,
) {
    val height get() = end - start + 1
    val center get() = (start + end) / 2f
}

private class Block(
    val lines: List<TextLine>,
) {
    val top = lines.first().start
    val bottom = lines.last().end
    var left = Int.MAX_VALUE
    var right = Int.MIN_VALUE
    var ink = 0
}

/** [skewDegrees] saat yönünde artı; [linePitch] kare pikselinde satır aralığıdır. */
class TextBlock(
    val skewDegrees: Int,
    val linePitch: Float,
    val corners: List<FramePoint>,
)

/** Satır izdüşümüyle eğimi, satırları ve kadraj ortasına en yakın yazı bloğunu bulur. */
class TextLayout {
    private val projection = Projection()

    fun find(
        ink: InkPoints,
        width: Int,
        height: Int,
    ): TextBlock? {
        val skew = projection.align(ink, width, height)
        val lines = readLines()
        val blocks = if (lines.isEmpty()) emptyList() else measure(ink, split(lines))
        val chosen = nearest(blocks.filter { it.ink >= MIN_BLOCK_INK }, width / 2f, height / 2f)
        return chosen?.let { TextBlock(skew, pitch(it.lines), corners(it)) }
    }

    private fun readLines(): List<TextLine> {
        val bins = projection.bins
        val offset = projection.offset
        val threshold = maxOf(MIN_LINE_INK, (bins.max() * LINE_FRACTION).roundToInt())
        val lines = ArrayList<TextLine>()
        var start = -1
        for (i in bins.indices) {
            val filled = bins[i] >= threshold
            if (filled && start < 0) start = i
            if (!filled && start >= 0) {
                if (i - start >= MIN_LINE_HEIGHT) lines.add(TextLine(start - offset, i - 1 - offset))
                start = -1
            }
        }
        return lines
    }

    private fun split(lines: List<TextLine>): List<Block> {
        val typical = lines.map { it.height }.sorted()[lines.size / 2]
        val limit = maxOf(MIN_BLOCK_GAP, (typical * BLOCK_GAP).roundToInt())
        val blocks = ArrayList<Block>()
        var from = 0
        for (i in 1..lines.size) {
            if (i == lines.size || lines[i].start - lines[i - 1].end > limit) {
                blocks.add(Block(lines.subList(from, i)))
                from = i
            }
        }
        return blocks
    }

    private fun measure(
        ink: InkPoints,
        blocks: List<Block>,
    ): List<Block> {
        for (i in 0 until ink.size) {
            val row = projection.row(ink.xs[i], ink.ys[i])
            val block = blocks.firstOrNull { row >= it.top && row <= it.bottom } ?: continue
            val column = projection.column(ink.xs[i], ink.ys[i])
            block.left = minOf(block.left, column)
            block.right = maxOf(block.right, column)
            block.ink++
        }
        return blocks
    }

    private fun nearest(
        blocks: List<Block>,
        centerX: Float,
        centerY: Float,
    ): Block? {
        val column = projection.column(centerX.toInt(), centerY.toInt())
        val row = projection.row(centerX.toInt(), centerY.toInt())
        return blocks.minByOrNull {
            val dx = maxOf(it.left - column, column - it.right, 0)
            val dy = maxOf(it.top - row, row - it.bottom, 0)
            hypot(dx.toFloat(), dy.toFloat())
        }
    }

    private fun pitch(lines: List<TextLine>): Float {
        if (lines.size < 2) return lines.first().height * SINGLE_LINE_PITCH
        val steps = lines.zipWithNext { a, b -> b.center - a.center }.sorted()
        return steps[steps.size / 2]
    }

    private fun corners(block: Block): List<FramePoint> {
        val left = block.left - PADDING
        val right = block.right + PADDING
        val top = block.top - PADDING
        val bottom = block.bottom + PADDING
        return listOf(
            projection.point(left, top),
            projection.point(right, top),
            projection.point(right, bottom),
            projection.point(left, bottom),
        )
    }
}
