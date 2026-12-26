// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.block

import com.yanlisdefteri.imaging.text.Blob
import kotlin.math.abs

/** Widest blank, in text heights, between two answer choices on one row. */
private const val CHOICE_GAP = 8

/** Left and right limit of the question's text column, in analysis pixels. */
class Column(
    val left: Double,
    val right: Double,
) {
    fun holds(x: Double): Boolean = x >= left && x <= right

    val width: Double get() = right - left
}

private class Span(
    var left: Int,
    var right: Int,
    var bottom: Double,
)

/** Joins chains on one baseline across word gaps, never across a rule. */
private fun rowsOf(
    chains: List<List<Blob>>,
    em: Double,
    junk: Junk,
): List<Span> {
    val rows = ArrayList<Span>()
    for (chain in chains.sortedBy { line -> line.minOf { it.x } }) {
        val left = chain.minOf { it.x }
        val right = chain.maxOf { it.x + it.w }
        val bottom = chain.map { it.bottom }.sorted()[chain.size / 2]
        val row =
            rows.firstOrNull { row ->
                val gap = left - row.right
                gap < 2.5 * em && abs(row.bottom - bottom) < 0.5 * em && junk.barriers.none { it > row.right && it < left }
            }
        if (row == null) {
            rows.add(Span(left, right, bottom))
        } else {
            row.right = maxOf(row.right, right)
            row.bottom = bottom
        }
    }
    return rows
}

/** Pushes the limits out to marks well inside the hint, stopping at rules. */
private fun widened(
    sheet: Sheet,
    junk: Junk,
    text: Column,
    foreign: (Blob) -> Boolean,
): Column {
    val inset = 0.05 * sheet.hintBox.w
    val free = junk.barriers.filter { it < text.left }.maxOrNull() ?: -1.0
    val stop = junk.barriers.filter { it > text.right }.minOrNull() ?: Double.MAX_VALUE
    val deep =
        sheet.letters.filter { mark ->
            !foreign(mark) && mark.cx > free && mark.cx < stop && sheet.inside(mark.cx, mark.cy, inset)
        }
    val left = minOf(text.left, deep.minOfOrNull { it.x.toDouble() } ?: text.left)
    var right = maxOf(text.right, deep.maxOfOrNull { (it.x + it.w).toDouble() } ?: text.right)
    // widely spaced choices run past a tight box; only a column rule makes following them safe
    if (stop < Double.MAX_VALUE) right = followed(sheet, Column(left, right), stop, foreign)
    return Column(left, right)
}

/** Walks right along the rows of the column up to the rule at [stop]. */
private fun followed(
    sheet: Sheet,
    column: Column,
    stop: Double,
    foreign: (Blob) -> Boolean,
): Double {
    val (anchors, past) =
        sheet.letters.filter { it.cx < stop && !foreign(it) && it.cx >= column.left }.partition { column.holds(it.cx) }
    var edge = column.right
    for (mark in past.sortedBy { it.x }) {
        val level = anchors.any { abs(it.cy - mark.cy) < 0.5 * sheet.em }
        if (level && mark.x - edge < CHOICE_GAP * sheet.em) edge = maxOf(edge, (mark.x + mark.w).toDouble())
    }
    return edge
}

fun covers(
    outer: Blob,
    mark: Blob,
): Boolean = mark.cx >= outer.x && mark.cx <= outer.x + outer.w && mark.cy >= outer.y && mark.cy <= outer.y + outer.h

/** Pictures that run far past the text column: headers, margins, the desk; never part of the question. */
fun outsizedOf(
    sheet: Sheet,
    text: Column,
): List<Blob> =
    sheet.figures.filter {
        val past = maxOf(text.left - it.x, it.x + it.w - text.right)
        val touches = it.x <= 2 || it.y <= 2 || it.x + it.w >= sheet.width - 2 || it.y + it.h >= sheet.height - 2
        val long = maxOf(it.w, it.h) > 8 * sheet.em
        // a picture lying within the hint is the question's, however far from the text it sits
        // a shadow runs off the window and lies only partly in the hint
        val stray = touches && (!sheet.inside(it) || sheet.held(it) < 0.6)
        long && !sheet.holds(it) && (past > 4 * sheet.em || it.w > 1.4 * text.width || stray)
    }

/** The column, the pictures that are not the question's and the test for marks that are page furniture. */
class Scope(
    val column: Column,
    val outsized: Set<Blob>,
    val foreign: (Blob) -> Boolean,
)

/** Long coloured patches that leave the column: header bands, printed frames, margins. */
private fun trimmings(
    sheet: Sheet,
    text: Column,
): Set<Int> {
    val em = sheet.em
    val asked = sheet.letters.filter { sheet.inside(it) }
    val under = asked.groupingBy { sheet.paint.under(it) }.eachCount()
    return sheet.paint.patches.indices
        .filter { i ->
            val patch = sheet.paint.patches[i]
            val leaves = patch.x < text.left - 0.3 * em || patch.x + patch.w > text.right + 0.3 * em
            // a patch under most of the asked text is tinted paper, not furniture
            val own = sheet.holds(patch)
            leaves && !own && maxOf(patch.w, patch.h) > 8 * em && (under[i + 1] ?: 0) * 2 < asked.size
        }.map { it + 1 }
        .toSet()
}

/** Lowest row of a header band and highest row of a footer band that bleed past the column. */
private fun headAndFoot(
    sheet: Sheet,
    text: Column,
    painted: Set<Int>,
): Pair<Double, Double> {
    val reach = 3 * sheet.em
    val bleeding =
        painted
            .filter { id ->
                val patch = sheet.paint.patches[id - 1]
                patch.x < text.left - reach || patch.x + patch.w > text.right + reach
            }.toSet()
    val middle = (sheet.hintBox.y + sheet.hintBox.h / 2).coerceIn(0, sheet.height - 1)
    val solid = { y: Int -> sheet.paint.cover(y, text.left, text.right, bleeding) > 0.6 }
    if (bleeding.isEmpty()) return 0.0 to sheet.height.toDouble()
    // only something with real thickness is a band; a dashed or ruled line never cuts the question
    val bands = runsOf(sheet.height, solid).filter { it.last - it.first + 1 >= 0.8 * sheet.em }
    val ceiling = bands.lastOrNull { it.first < middle }?.let { minOf(it.last, middle - 1) } ?: 0
    val floor = bands.firstOrNull { it.last >= middle }?.let { maxOf(it.first, middle) } ?: sheet.height
    return ceiling.toDouble() to floor.toDouble()
}

private fun runsOf(
    size: Int,
    on: (Int) -> Boolean,
): List<IntRange> {
    val runs = ArrayList<IntRange>()
    var from = -1
    for (i in 0..size) {
        val set = i < size && on(i)
        if (set && from < 0) from = i
        if (!set && from >= 0) {
            runs.add(from until i)
            from = -1
        }
    }
    return runs
}

/** The approved method: the extent of the long lines; null when the hint holds no text line. */
fun textColumn(
    sheet: Sheet,
    junk: Junk,
): Column? {
    val own = sheet.chains.filter { chain -> chain.count { sheet.inside(it) } * 2 >= chain.size }
    val rows = rowsOf(own, sheet.em, junk)
    val longest = rows.maxOfOrNull { it.right - it.left } ?: return null
    val long = rows.filter { it.right - it.left >= 0.6 * longest }
    return Column(long.minOf { it.left }.toDouble(), long.maxOf { it.right }.toDouble())
}

/** The text column plus short rows (choices, labels) that reach past it. */
fun columnOf(
    sheet: Sheet,
    junk: Junk,
): Scope {
    val inside = sheet.letters.filter { sheet.inside(it) }
    val fallback =
        Column(
            inside.minOfOrNull { it.x.toDouble() } ?: sheet.hintBox.x.toDouble(),
            inside.maxOfOrNull { (it.x + it.w).toDouble() } ?: (sheet.hintBox.x + sheet.hintBox.w).toDouble(),
        )
    val text = textColumn(sheet, junk) ?: fallback
    // a first widening, so that pictures are judged against the short rows too
    val wide = widened(sheet, junk, text) { it in junk.dashes }
    val outsized = outsizedOf(sheet, wide).toSet()
    // a low outsized picture is a header band, so the white letters on it are not question text either
    val bands = outsized.filter { it.h < 10 * sheet.em }
    val painted = trimmings(sheet, wide)
    val (ceiling, floor) = headAndFoot(sheet, wide, painted)
    val foreign = { mark: Blob ->
        mark.cy < maxOf(ceiling, junk.head) || mark.cy > floor || mark in junk.dashes || sheet.paint.under(mark) in painted ||
            bands.any { covers(it, mark) }
    }
    return Scope(widened(sheet, junk, text, foreign), outsized, foreign)
}
