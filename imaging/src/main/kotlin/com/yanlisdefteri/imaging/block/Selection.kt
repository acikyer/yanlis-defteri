// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.block

import com.yanlisdefteri.imaging.text.Blob

/** Gap, in text heights, above which two rows belong to different blocks. */
internal const val BLOCK_GAP = 4.5
private const val FIGURE_WEIGHT = 12
private const val ROW_GAP = 2.0
private const val STRAY_ROWS = 1
private const val BADGE_SIZE = 4.5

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

/** Short runs hanging left of the column, where a question number is printed. */
internal fun numbersOf(
    sheet: Sheet,
    junk: Junk,
    column: Column,
): List<Blob> {
    val em = sheet.em
    val wall = junk.barriers.filter { it < column.left }.maxOrNull() ?: -1.0
    return sheet.letters.filter {
        it !in junk.dashes && it.x > wall && it.x >= column.left - 4 * em && it.x + it.w <= column.left - 0.2 * em &&
            it.h > 0.6 * em && it.h < 1.8 * em && it.h < 2.8 * it.w
    }
}

/** Large question numbers and badges: at or left of the column edge, level with the first line, in the hint. */
internal fun badgesOf(
    sheet: Sheet,
    junk: Junk,
    scope: Scope,
    box: Box,
): List<Blob> {
    val em = sheet.em
    val column = scope.column
    val wall = junk.barriers.filter { it < column.left }.maxOrNull() ?: -1.0
    return sheet.marks.filter {
        val sized = it.h >= 1.8 * em && it.h < BADGE_SIZE * em && it.w < BADGE_SIZE * em && it.h < 2.8 * it.w && it.w < 2 * it.h
        // a badge may already have pulled the column out to itself
        val near = it.x + it.w >= column.left - 2.5 * em && it.x <= column.left + 0.5 * em
        val beside = near && it.x > wall
        val level = it.y < box.top + 1.5 * em && it.y + it.h > box.top
        sized && beside && level && sheet.inside(it) && it !in junk.dashes && !scope.foreign(it)
    }
}

private fun weight(
    item: Blob,
    figures: Set<Blob>,
): Int = if (item in figures) FIGURE_WEIGHT else 1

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

/** Keeps the blocks that lie mostly inside the hint. */
internal fun chosen(
    sheet: Sheet,
    blocks: List<List<Blob>>,
    figures: Set<Blob>,
): List<Blob> {
    fun mostlyInside(block: List<Blob>): Boolean {
        val inside = block.filter { sheet.inside(it) }.sumOf { weight(it, figures) }
        return inside * 2 >= block.sumOf { weight(it, figures) } || reachOf(sheet, block).cutShort
    }
    // a rough box misses a row at each end; more than that outside it belongs to a close neighbour
    val kept =
        blocks
            .flatMap { block ->
                if (reachOf(sheet, block).overrun) blocksOf(block, ROW_GAP * sheet.em, emptyList()) else listOf(block)
            }.filter(::mostlyInside)
    return kept.ifEmpty { listOfNotNull(blocks.maxByOrNull { block -> block.count { sheet.inside(it) } }) }.flatten()
}
