// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.block

import com.yanlisdefteri.imaging.text.Blob
import kotlin.math.abs

// lines shorter than page rules still hold an answer; below this they are minus signs and fraction bars
private const val SHORT_LINE = 2.5
private const val MIN_DOTS = 10

// an empty frame to write in is lower than a picture and mostly blank inside its outline
private const val FRAME_HEIGHT = 3.3
private const val FRAME_INK = 0.4

private fun isAnswerFrame(
    mark: Blob,
    em: Double,
): Boolean =
    mark.w >= SHORT_LINE * em && mark.h >= 0.8 * em && mark.h < FRAME_HEIGHT * em && mark.area < FRAME_INK * mark.w * mark.h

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

/** Lines too short to be page rules, and low frames. */
private fun shortRows(
    sheet: Sheet,
    junk: Junk,
    scope: Scope,
): List<List<Blob>> {
    val em = sheet.em
    val walls = junk.walls(scope.column)
    val long = junk.drawn.flatten().toSet()
    return sheet.marks
        .filter {
            val line = it.w >= SHORT_LINE * em && isThinLine(it, em)
            val writable = (line || isAnswerFrame(it, em)) && it !in junk.dashes && it !in long
            val here = scope.column.holds(it.cx) || sheet.wellInside(it)
            writable && here && it.cx in walls && !scope.foreign(it)
        }.map { listOf(it) }
}

/** Ruled and dotted lines of the question, top down; each counts whole and grows [box]. */
internal fun linesOfTheQuestion(
    sheet: Sheet,
    junk: Junk,
    scope: Scope,
    box: Box,
    own: List<Blob>,
): List<Blob> {
    val em = sheet.em
    val taken = ArrayList<Blob>()
    val lines = junk.drawn + shortRows(sheet, junk, scope) + dotRows(sheet, junk, scope)
    for (line in lines.sortedBy { line -> line.sumOf { it.cy } / line.size }) {
        val level = line.sumOf { it.cy } / line.size
        val held = line.count { sheet.inside(it) } * 2 >= line.size
        // text in between would be a neighbour's, so only a blank may be bridged
        val blank = sheet.letters.none { it.cy > box.bottom + em / 2 && it.cy < level && sheet.inside(it) }
        val near = level < box.bottom + 2 * em || blank
        if (held && near && own.any { it.cy < level }) {
            line.forEach { box.add(it) }
            taken.addAll(line)
        }
    }
    return taken
}
