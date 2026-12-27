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
    starts: List<Blob>,
    junk: Junk,
): List<Blob> {
    val em = sheet.em
    val column = scope.column
    val walls = junk.walls(column)
    val pictures = sheet.figures.filter { it !in scope.outsized && !scope.foreign(it) }
    val figures =
        pictures
            // a picture lying mostly beyond the hint is a shadow or a neighbour's, and would bridge blocks
            .filter { sheet.held(it) > 0.3 && (column.holds(it.cx) || (sheet.wellInside(it) && it.cx in walls)) }
            .toSet()
    val letters =
        sheet.letters.filter {
            val near = column.holds(it.cx) || (sheet.inside(it) && it.cx in walls && figures.any { f -> f.near(it, em) })
            near && !scope.foreign(it) && it.h < 3 * em
        }
    val items = letters + figures
    if (items.isEmpty()) return emptyList()
    return withoutStrays(sheet, chosen(sheet, blocksOf(items, BLOCK_GAP * em, starts), figures, starts), figures)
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
        val own = it !in junk.dashes && it !in scope.outsized && !scope.foreign(it)
        val long = maxOf(it.w, it.h) > 3 * em && sheet.holds(it) && own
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
    val (near, past) =
        sheet.marks
            .filter { mark ->
                val small = mark.w < 12 * em && mark.h < 2 * em && mark.area > 8
                val free = !scope.foreign(mark) && !junk.besideRule(mark, em)
                small && free && mark.cx >= column.left - 0.5 * em && mark.cx in walls
            }.partition { it.cx <= column.right + em }
    return near + tails(near, past, em)
}

/** Letter strokes that carry a word on past the column, such as a last thin "III". */
private fun tails(
    near: List<Blob>,
    past: List<Blob>,
    em: Double,
): List<Blob> {
    val word = near.filter { it.h > 0.6 * em }.toMutableList()
    val found = ArrayList<Blob>()
    for (mark in past.filter { it.h > 0.6 * em }.sortedBy { it.x }) {
        val joins =
            word.any {
                val level = it.y < mark.y + mark.h && mark.y < it.y + it.h
                level && (mark.x - it.x - it.w).toDouble() in -em..0.4 * em
            }
        if (joins) {
            word.add(mark)
            found.add(mark)
        }
    }
    return found
}

/** The rectangle of the question the hint points at; null when nothing printed is found there. */
private fun blockOn(sheet: Sheet): Found? {
    val junk = junkOf(sheet)
    val scope = columnOf(sheet, junk)
    val em = sheet.em
    val numbers = numbersOf(sheet, junk, scope.column)
    val lines = ownLineNumbers(sheet, junk, scope)
    // where numbers hang beside the column, a numbered line inside it is a premise, not another question
    val tucked = if (numbers.isEmpty()) outdentedNumbers(sheet, scope) else emptyList()
    val emblems = badgeStarts(sheet, junk, scope)
    val own = ownMarks(sheet, scope, numbers + lines + tucked + emblems, junk)
    if (own.isEmpty()) return null
    val box = boxOf(own)
    val head = headOf(emblems, box.top, em)
    val hanging = numbers.filter { it.cy > box.top - 3 * em && it.cy < box.bottom }
    hanging.forEach { box.add(it) }
    val set = setNumbers(sheet, lines, box)
    set.forEach { box.add(it) }
    strokes(sheet, junk, scope, box).forEach { box.add(it) }
    val badges = badgesOf(sheet, junk, scope, box)
    badges.forEach { box.add(it) }
    val answer = linesOfTheQuestion(sheet, junk, scope, box, own)
    val wall = junk.barriers.filter { it < scope.column.left }.maxOrNull() ?: -1.0
    // pen circles around the number belong to it
    val circles = sheet.marks.filter { it.w < 5 * em && it.h < 5 * em && it.cx > wall && hanging.any(it::around) }
    circles.forEach { box.add(it) }
    val joined = absorb(sheet, box, looseMarks(sheet, junk, scope).filter { it.cy > head })
    // printed colour rules that pen strokes drag into the box are erased
    val erase = junk.dashed.filter { box.gapTo(it) == 0 }
    val lined = junk.drawn.flatten() + strokes(sheet, junk, scope, box)
    val kept = own + set + hanging + badges + circles + answer + joined + lined.filter { box.holds(it) }
    return Found(padded(sheet, box), erase.map(::rectOf), kept.map(::rectOf))
}

/** Finds the question inside the flattened window [bgr], given the hint polygon [outline] in its pixels. */
fun questionBlock(
    bgr: Mat,
    outline: List<Point>,
): Found? = blockOn(readSheet(bgr, outline))
