// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.block

import com.yanlisdefteri.imaging.text.Blob

/** Gap, in text heights, above which two rows belong to different blocks. */
internal const val BLOCK_GAP = 4.5
private const val FIGURE_WEIGHT = 12
private const val ROW_GAP = 2.0
private const val STRAY_ROWS = 1
private const val HELD = 0.7
private const val HELD_ROWS = 3
private const val SIDE = 0.08
private const val CHOICE_SPACE = 2.5

private class Band(
    val items: MutableList<Blob>,
    var bottom: Int,
)

/** Items grouped into blocks; a hanging question number always starts a new one. */
internal fun blocksOf(
    items: List<Blob>,
    gap: Double,
    numbers: List<Blob>,
): List<List<Blob>> {
    val blocks = ArrayList<Band>()
    for (item in items.sortedBy { it.y }) {
        val last = blocks.lastOrNull()
        val numbered = last != null && item.y >= last.bottom && numbers.any { it.y < item.y + item.h && item.y < it.y + it.h }
        if (last == null || item.y - last.bottom > gap || numbered) {
            blocks.add(Band(mutableListOf(item), item.y + item.h))
        } else {
            last.items.add(item)
            last.bottom = maxOf(last.bottom, item.y + item.h)
        }
    }
    return blocks.map { it.items }
}

internal fun rowsOf(items: List<Blob>): List<List<Blob>> = blocksOf(items, 0.0, emptyList())

/** A lone small mark set apart above or below the question is a fleck of the page, not text. */
internal fun withoutStrays(
    sheet: Sheet,
    items: List<Blob>,
    figures: Set<Blob>,
): List<Blob> {
    val em = sheet.em
    val rows = rowsOf(items).toMutableList()

    // a letter sized mark inside the hint may be the label of a figure
    fun lone(row: List<Blob>) = row.size == 1 && row[0] !in figures && (row[0].h < 0.7 * em || !sheet.inside(row[0]))

    fun apart(
        above: List<Blob>,
        below: List<Blob>,
    ) = below.minOf { it.y } - above.maxOf { it.y + it.h } > 0.5 * em
    // flecks often come in a stack, so each is measured against the nearest real row
    while (rows.size > 1 && lone(rows.first()) && apart(rows.first(), rows.firstOrNull { !lone(it) } ?: rows[1])) {
        rows.removeAt(0)
    }
    while (rows.size > 1 && lone(rows.last()) && apart(rows.lastOrNull { !lone(it) } ?: rows[rows.size - 2], rows.last())) {
        rows.removeAt(rows.lastIndex)
    }
    return rows.flatten()
}

/** Rows of a block that the hint misses, above and below it, and how many it holds. */
private class Reach(
    val above: Int,
    val below: Int,
    val held: Int,
) {
    // more rows than a rough box would miss lie above or below the hint
    val overrun: Boolean get() = maxOf(above, below) > STRAY_ROWS

    // counted by rows, as the letters on the missed row depend on its wording and typeface
    val cutShort: Boolean get() = !overrun && held > 0 && held >= above + below
}

private fun reachOf(
    sheet: Sheet,
    block: List<Blob>,
): Reach {
    val middle = sheet.hintBox.y + sheet.hintBox.h / 2.0
    val (held, rest) = rowsOf(block).partition { row -> row.count { sheet.inside(it) } * 2 >= row.size }
    // a row the hint edge runs through was boxed by the user, so it is not one the box missed
    val missed = rest.filter { row -> row.none { sheet.inside(it) } }
    val above = missed.count { it.first().cy < middle }
    return Reach(above, missed.size - above, held.size)
}

/** Three or more short runs set wide apart, the way answer choices are printed on one row. */
private fun spread(
    row: List<Blob>,
    em: Double,
): Boolean = row.sortedBy { it.x }.zipWithNext().count { (a, b) -> b.x - (a.x + a.w) > CHOICE_SPACE * em } >= 2

/** Whether a mark stands at the very side of the hint, where logos and edge strips run past several questions. */
private fun atSide(
    sheet: Sheet,
    mark: Blob,
): Boolean {
    val middle = mark.x + mark.w / 2.0 - sheet.hintBox.x
    return middle < SIDE * sheet.hintBox.w || middle > (1 - SIDE) * sheet.hintBox.w
}

/** Cuts a block that runs well past the hint; what the hint does not hold and what stands at its side must not bridge the cut. */
private fun separated(
    sheet: Sheet,
    block: List<Blob>,
    figures: Set<Blob>,
): List<List<Blob>> {
    val (loose, solid) = block.partition { (it in figures && sheet.held(it) <= HELD) || atSide(sheet, it) }
    if (solid.isEmpty() || !reachOf(sheet, solid).overrun) return listOf(block)
    val pieces = blocksOf(solid, ROW_GAP * sheet.em, emptyList()).map { it.toMutableList() }

    fun away(
        piece: List<Blob>,
        mark: Blob,
    ) = maxOf(piece.minOf { it.y } - mark.cy, mark.cy - piece.maxOf { it.y + it.h }, 0.0)
    // it stays with whatever it lies beside, so nothing is lost here
    loose.forEach { mark -> pieces.minBy { away(it, mark) }.add(mark) }
    return pieces
}

/** The rows the hint holds of a block that runs well past it; a row or two at its top may be the end of the neighbour above. */
private fun heldRows(
    sheet: Sheet,
    block: List<Blob>,
): List<Blob> {
    val reach = reachOf(sheet, block)
    if (!reach.overrun || reach.held < if (reach.above > reach.below) HELD_ROWS else 2) return emptyList()
    return rowsOf(block).filter { row -> row.any { sheet.inside(it) } }.flatten()
}

private fun startsQuestion(
    block: List<Blob>,
    starts: List<Blob>,
): Boolean {
    val first = rowsOf(block).first()
    return starts.any { number -> first.any { it.y < number.y + number.h && number.y < it.y + it.h } }
}

/** Keeps the blocks that lie mostly inside the hint. */
internal fun chosen(
    sheet: Sheet,
    blocks: List<List<Blob>>,
    figures: Set<Blob>,
    starts: List<Blob>,
): List<Blob> {
    // a rough box misses a row at each end; more than that outside it belongs to a close neighbour
    val parts = blocks.flatMap { block -> separated(sheet, block, figures) }

    fun weigh(block: List<Blob>) = block.sumOf { if (it in figures) FIGURE_WEIGHT else 1 }

    // rows missed only above belong to the neighbour above when another question starts inside the hint
    fun neighbours(block: List<Blob>): Boolean {
        val end = block.maxOf { it.y + it.h }
        val next = parts.filter { other -> other.minOf { it.y } >= end && other.count { sheet.inside(it) } * 2 >= other.size }
        // a number set further in than this block's own text is a premise of the same question
        val outer = starts.filter { it.x < block.minOf { mark -> mark.x } + 0.8 * sheet.em }
        val asked = next.any { other -> startsQuestion(other, outer) }
        val closed = next.isNotEmpty() && spread(rowsOf(block).last(), sheet.em)
        return reachOf(sheet, block).below == 0 && (asked || closed)
    }

    fun mostlyInside(block: List<Blob>): Boolean {
        val inside = weigh(block.filter { sheet.inside(it) })
        return inside * 2 >= weigh(block) || (reachOf(sheet, block).cutShort && !neighbours(block))
    }
    val (kept, dropped) = parts.partition(::mostlyInside)
    // a picture or shadow can run a neighbour's lines into a block; what is clearly pointed at stays
    val pointed =
        dropped
            .filter { block -> block.any { it in figures } }
            .flatMap { block -> block.filter { sheet.deep(it, sheet.em) } }
    val main = kept.ifEmpty { listOfNotNull(blocks.maxByOrNull { block -> block.count { sheet.inside(it) } }) }.flatten()
    return (main + pointed + dropped.flatMap { heldRows(sheet, it) }).distinct()
}
