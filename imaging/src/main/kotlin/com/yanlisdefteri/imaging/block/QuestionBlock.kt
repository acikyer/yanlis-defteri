// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.block

import com.yanlisdefteri.imaging.text.Blob
import org.opencv.core.Mat
import org.opencv.core.Point
import org.opencv.core.Rect

private fun rectOf(mark: Blob) = Rect(mark.x, mark.y, mark.w, mark.h)

private fun Blob.around(mark: Blob): Boolean = covers(this, mark)

private fun Blob.near(
    mark: Blob,
    reach: Double,
): Boolean = mark.cx > x - 2 * reach && mark.cx < x + w + 2 * reach && mark.cy > y - 2 * reach && mark.cy < y + h + 2 * reach

/** The marks of the asked question itself: its lines and pictures. */
private fun ownMarks(
    sheet: Sheet,
    scope: Scope,
    numbers: List<Blob>,
    junk: Junk,
): List<Blob> {
    val em = sheet.em
    val column = scope.column
    val walls = junk.walls(column)
    val pictures = sheet.figures.filter { it !in scope.outsized && !scope.foreign(it) }
    val figures =
        pictures
            .filter { column.holds(it.cx) || (sheet.wellInside(it) && it.cx in walls) }
            .toSet()
    val letters =
        sheet.letters.filter {
            val near = column.holds(it.cx) || (sheet.inside(it) && it.cx in walls && figures.any { f -> f.near(it, em) })
            near && !scope.foreign(it) && it.h < 3 * em
        }
    val items = letters + figures
    if (items.isEmpty()) return emptyList()
    return withoutStrays(sheet, chosen(sheet, blocksOf(items, BLOCK_GAP * em, numbers), figures), figures)
}

/** Long thin lines (axes, segments) join only the already chosen block, so they cannot bridge to a neighbour. */
private fun strokes(
    sheet: Sheet,
    junk: Junk,
    scope: Scope,
    box: Box,
): List<Blob> {
    val em = sheet.em
    val walls = junk.walls(scope.column)
    return sheet.marks.filter {
        val long = maxOf(it.w, it.h) > 3 * em && sheet.holds(it) && it !in junk.dashes && !scope.foreign(it)
        val level = it.y < box.bottom + em && it.y + it.h > box.top - em
        long && level && (scope.column.holds(it.cx) || sheet.wellInside(it)) && it.cx in walls
    }
}

/** Small marks close enough to the column to be punctuation or pen strokes of the question. */
private fun looseMarks(
    sheet: Sheet,
    junk: Junk,
    scope: Scope,
): List<Blob> {
    val em = sheet.em
    val column = scope.column
    val walls = junk.walls(column)
    return sheet.marks.filter { mark ->
        val small = mark.w < 12 * em && mark.h < 2 * em && mark.area > 8
        val near = mark.cx >= column.left - 0.5 * em && mark.cx <= column.right + em
        small && near && mark.cx in walls && !scope.foreign(mark) && !junk.besideRule(mark, em)
    }
}

/** A drawn line lies mostly in the hint, within the block and under some of the question's text. */
private fun partOfQuestion(
    sheet: Sheet,
    box: Box,
    line: List<Blob>,
    written: List<Blob>,
): Boolean {
    val level = line.map { it.cy }.average()
    val within = line.count { sheet.inside(it) } * 2 >= line.size && level < box.bottom + 2 * sheet.em
    return within && written.count { it.cy < level - sheet.em } >= 5
}

/** The rectangle of the question the hint points at; null when nothing printed is found there. */
private fun blockOn(sheet: Sheet): Found? {
    val junk = junkOf(sheet)
    val scope = columnOf(sheet, junk)
    val em = sheet.em
    val numbers = numbersOf(sheet, junk, scope.column)
    val own = ownMarks(sheet, scope, numbers, junk)
    if (own.isEmpty()) return null
    val box = boxOf(own)
    val hanging = numbers.filter { it.cy > box.top - 3 * em && it.cy < box.bottom }
    hanging.forEach { box.add(it) }
    strokes(sheet, junk, scope, box).forEach { box.add(it) }
    // a line across the question counts whole, also where it runs past the text
    val written = own.filter { it in sheet.letters }
    junk.drawn
        .filter { line -> partOfQuestion(sheet, box, line, written) }
        .forEach { line -> line.forEach { box.add(it) } }
    val wall = junk.barriers.filter { it < scope.column.left }.maxOrNull() ?: -1.0
    // pen circles around the number belong to it
    val circles = sheet.marks.filter { it.w < 5 * em && it.h < 5 * em && it.cx > wall && hanging.any(it::around) }
    circles.forEach { box.add(it) }
    val joined = absorb(sheet, box, looseMarks(sheet, junk, scope))
    // printed colour rules that pen strokes drag into the box are erased
    val erase = junk.dashed.filter { box.gapTo(it) == 0 }
    val lined = junk.drawn.flatten() + strokes(sheet, junk, scope, box)
    val kept = own + hanging + circles + joined + lined.filter { box.holds(it) }
    return Found(padded(sheet, box), erase.map(::rectOf), kept.map(::rectOf))
}

/** Finds the question inside the flattened window [bgr], given the hint polygon [outline] in its pixels. */
fun questionBlock(
    bgr: Mat,
    outline: List<Point>,
): Found? = blockOn(readSheet(bgr, outline))
