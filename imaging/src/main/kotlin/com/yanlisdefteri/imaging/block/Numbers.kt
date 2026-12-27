// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.block

import com.yanlisdefteri.imaging.text.Blob
import kotlin.math.abs

// badges run from small dots to wide pills and tall squares, set well apart from the text
private const val BADGE_SIZE = 4.5
private const val BADGE_WIDTH = 10
private const val BADGE_HEIGHT = 8
private const val BADGE_REACH = 8.0
private const val RING_SIZE = 6.5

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
        above && sheet.deep(it, -sheet.em)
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

private fun filled(
    mark: Blob,
    em: Double,
): Boolean = mark.area * 2 > mark.w * mark.h && mark.h < BADGE_HEIGHT * em && mark.w < BADGE_WIDTH * em

// past the common badge size and place only a filled shape is one; sparse ones are shadows and neighbours' letters
private fun badgeSized(
    mark: Blob,
    em: Double,
    solid: Boolean,
): Boolean {
    val common = maxOf(mark.w, mark.h) < BADGE_SIZE * em
    return mark.h >= 1.5 * em && (common || solid) && mark.h < 2.8 * mark.w && mark.w < 5 * mark.h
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
    val printed = sheet.marks.filter { sheet.inside(it) && it !in junk.dashes && !scope.foreign(it) }
    return printed.filter {
        val solid = filled(it, em)
        // a badge may already have pulled the column out to itself
        val reach = if (solid) BADGE_REACH else 2.5
        val near = it.x + it.w >= column.left - reach * em && it.x <= column.left + 0.5 * em
        val badge = badgeSized(it, em, solid) && it.x > wall
        val ring = ringed(it, em) && it.cx > wall
        near && (badge || ring) && box.topRow(it, em)
    }
}

/** A pen ring round the number: wider than any badge, but almost all hollow. */
private fun ringed(
    ring: Blob,
    em: Double,
): Boolean {
    val sized = ring.h >= 1.8 * em && ring.h < RING_SIZE * em && ring.w < RING_SIZE * em && ring.w < 2 * ring.h
    return sized && ring.h < 2 * ring.w && ring.area < 0.3 * ring.w * ring.h
}

private fun Box.topRow(
    mark: Blob,
    em: Double,
): Boolean = mark.y < top + 1.5 * em && mark.y + mark.h > top
