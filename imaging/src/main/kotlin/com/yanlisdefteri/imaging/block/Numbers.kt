// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.block

import com.yanlisdefteri.imaging.text.Blob
import kotlin.math.abs

// a tight or shifted hint often starts a few letters into the question, past its number
private const val HINT_SLACK = 3.0

/** [mark], or where it would be moved right by the slack; one cut by the window edge is page furniture. */
internal fun Sheet.reached(mark: Blob): List<Blob> =
    if (mark.x <= 4) listOf(mark) else listOf(mark, mark.copy(x = mark.x + (HINT_SLACK * em).toInt()))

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

private fun numberSized(
    mark: Blob,
    em: Double,
): Boolean = mark.h > 0.6 * em && mark.h < 1.8 * em && mark.w < 2.5 * em && mark.h < 4 * mark.w && mark.area > 12

/** Question numbers set on a line of their own, flush with the text rather than hanging beside it. */
internal fun ownLineNumbers(
    sheet: Sheet,
    junk: Junk,
    scope: Scope,
): List<Blob> {
    val em = sheet.em
    val left = scope.column.left
    val walls = junk.walls(scope.column)
    // a lone digit is often too small to count as a letter, so every mark is looked at
    return sheet.marks.filter {
        val flush = it.cx > left - 2 * em && it.cx < left + 1.5 * em && it.cx in walls
        flush && numberSized(it, em) && !scope.foreign(it) && dotted(sheet, it) && standsAlone(sheet, it)
    }
}

/** The number on the line just above the chosen block, when the hint clearly points at it too. */
internal fun setNumbers(
    sheet: Sheet,
    lines: List<Blob>,
    box: Box,
): List<Blob> =
    lines.filter {
        val above = it.bottom <= box.top + 0.3 * sheet.em && box.top - it.bottom < 3 * sheet.em
        above && sheet.reached(it).any { mark -> sheet.deep(mark, -2 * sheet.em) }
    }

// a lone letter labelling a figure has no full stop after it; a question number does
private fun dotted(
    sheet: Sheet,
    mark: Blob,
): Boolean =
    sheet.marks.any {
        val small = it.w < 0.4 * sheet.em && it.h < 0.4 * sheet.em
        val gap = it.x - mark.x - mark.w
        small && gap >= 0 && gap < 0.6 * sheet.em && abs(it.bottom - mark.bottom) < 0.3 * sheet.em
    }

/** Nothing far to the right shares the row of [mark], and it is no choice letter with its bracket. */
private fun standsAlone(
    sheet: Sheet,
    mark: Blob,
): Boolean {
    val row = sheet.marks.filter { it.area > 12 && it.y < mark.y + mark.h && mark.y < it.y + it.h }
    // a bracket reaches higher and lower than the digits and capitals it closes
    val bracketed =
        row.any {
            val gap = maxOf(it.x - (mark.x + mark.w), mark.x - (it.x + it.w))
            it.h > 0.6 * sheet.em && it !== mark && gap < 0.5 * sheet.em &&
                (it.h > 1.15 * mark.h || (mark.h > 1.15 * it.h && mark.w < 0.45 * mark.h))
        }
    return !bracketed &&
        sheet.letters.none {
            val level = it.y < mark.y + mark.h && mark.y < it.y + it.h
            level && it.x > mark.x + mark.w + 1.5 * sheet.em && it.x < mark.x + mark.w + 8 * sheet.em
        }
}

/** Numbers printed so close to the text that they fell into the column: the next line starts under the text, not under them. */
internal fun outdentedNumbers(
    sheet: Sheet,
    scope: Scope,
): List<Blob> {
    val em = sheet.em
    val own = sheet.letters.filter { scope.column.holds(it.cx) && !scope.foreign(it) }
    val rows = rowsOf(own)
    return sheet.marks.filter { mark ->
        val flush = mark.cx > scope.column.left - em && mark.cx < scope.column.left + 2 * em
        flush && numberSized(mark, em) && dotted(sheet, mark) && hangsOver(mark, own, rows, em)
    }
}

private fun hangsOver(
    mark: Blob,
    letters: List<Blob>,
    rows: List<List<Blob>>,
    em: Double,
): Boolean {
    val level = letters.filter { it.y < mark.y + mark.h && mark.y < it.y + it.h }
    // a second digit may stand before it, a word may not
    val led = level.count { it.x < mark.x } > 1
    val text = level.filter { it.x > mark.x + mark.w + 0.5 * em }.minOfOrNull { it.x }
    val below = rows.firstOrNull { row -> row.minOf { it.y } >= mark.y + mark.h }?.minOf { it.x }
    return !led && text != null && below != null && abs(text - below) < 0.5 * em
}
