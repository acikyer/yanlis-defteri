// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.block

import com.yanlisdefteri.imaging.text.Blob

// badges run from small dots to wide pills and tall squares, set well apart from the text
private const val BADGE_SIZE = 4.5
private const val BADGE_WIDTH = 10
private const val BADGE_HEIGHT = 8
private const val BADGE_REACH = 8.0
private const val RING_SIZE = 6.5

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

/** Large question numbers and badges: at or left of the column edge, level with the first line, in or just left of the hint. */
internal fun badgesOf(
    sheet: Sheet,
    junk: Junk,
    scope: Scope,
    box: Box,
): List<Blob> {
    val em = sheet.em
    val column = scope.column
    val wall = junk.barriers.filter { it < column.left }.maxOrNull() ?: -1.0
    val printed = sheet.marks.filter { sheet.reached(it).any(sheet::inside) && it !in junk.dashes && !scope.foreign(it) }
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

/** Badge numbers hanging left of the text: each starts a question, like a plain hanging number. */
internal fun badgeStarts(
    sheet: Sheet,
    junk: Junk,
    scope: Scope,
): List<Blob> {
    val em = sheet.em
    val left = scope.column.left
    val wall = junk.barriers.filter { it < left }.maxOrNull() ?: -1.0
    val hanging =
        sheet.marks.filter {
            val shaped = badgeSized(it, em, filled(it, em)) || ringed(it, em)
            // shapes flush with the text are premises or parts of a figure
            val beside = it.x + it.w <= left + 0.3 * em && it.x + it.w >= left - BADGE_REACH * em
            val pointed = it.x > 4 && sheet.reached(it).any(sheet::inside)
            shaped && beside && pointed && it.x > wall && it !in junk.dashes && !scope.foreign(it) && labels(sheet, it)
        }
    // only its upper part, so that a tall badge does not part the first line from the second
    return hanging.map { it.copy(h = minOf(it.h, (2 * em).toInt())) }
}

/** Top of the badge heading a block that starts at [top], else 0; nothing loose above it is absorbed. */
internal fun headOf(
    starts: List<Blob>,
    top: Int,
    em: Double,
): Int = starts.filter { it.y < top + em && it.y + it.h > top }.minOfOrNull { it.y } ?: 0

/** Text follows on the same row, as it does after a number. */
private fun labels(
    sheet: Sheet,
    badge: Blob,
): Boolean =
    sheet.letters.any {
        val level = it.cy > badge.y && it.cy < badge.y + badge.h
        level && it.x >= badge.x + badge.w && it.x - badge.x - badge.w < BADGE_REACH * sheet.em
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
