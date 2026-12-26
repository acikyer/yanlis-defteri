// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.block

import com.yanlisdefteri.imaging.text.Blob
import kotlin.math.abs

/** Widest blank, in text heights, between the question and the next ruled or dotted line for the answer. */
private const val LINE_GAP = 8
private const val MIN_DOTS = 10

/** Specks of paper and binding line up by chance, but not at one size and one pitch. */
private fun evenlySet(row: List<Blob>): Boolean =
    steady(row.zipWithNext { a, b -> b.cx - a.cx }) && steady(row.map { it.w.toDouble() })

private fun steady(values: List<Double>): Boolean {
    val usual = values.sorted()[values.size / 2]
    return values.count { abs(it - usual) <= maxOf(0.3 * usual, 1.0) } >= 0.8 * values.size
}

/** Rows of small evenly set dots, the way room for an answer is often printed. */
private fun dotRows(
    sheet: Sheet,
    junk: Junk,
    scope: Scope,
): List<List<Blob>> {
    val em = sheet.em
    val dots = sheet.marks.filter { it.w < 0.6 * em && it.h < 0.6 * em && it !in junk.dashes && !scope.foreign(it) }
    return grouped(dots, 0.25 * em) { it.cy }
        .flatMap { band -> grouped(band, 1.5 * em) { it.cx } }
        .filter { row -> row.size >= MIN_DOTS && row.last().cx - row.first().cx > 6 * em && evenlySet(row) }
}

/** Ruled and dotted lines of the question, top down; each counts whole and grows [box]. */
internal fun linesOfTheQuestion(
    sheet: Sheet,
    junk: Junk,
    scope: Scope,
    box: Box,
    written: List<Blob>,
): List<Blob> {
    val em = sheet.em
    val taken = ArrayList<Blob>()
    for (line in (junk.drawn + dotRows(sheet, junk, scope)).sortedBy { line -> line.sumOf { it.cy } / line.size }) {
        val level = line.sumOf { it.cy } / line.size
        val held = line.count { sheet.inside(it) } * 2 >= line.size
        // text in between would be a neighbour's, so only a blank may be bridged
        val blank = sheet.letters.none { it.cy > box.bottom + em / 2 && it.cy < level && sheet.inside(it) }
        val near = level < box.bottom + 2 * em || (level < box.bottom + LINE_GAP * em && blank)
        if (held && near && written.count { it.cy < level - em } >= 5) {
            line.forEach { box.add(it) }
            taken.addAll(line)
        }
    }
    return taken
}
