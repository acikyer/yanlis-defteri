// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.block

import com.yanlisdefteri.imaging.text.Blob

/** Hardly anything of the hint lies beyond the line at [x]: it parts the question from its neighbour. */
private fun edgesTheHint(
    sheet: Sheet,
    x: Double,
): Boolean {
    val asked = sheet.letters.filter { sheet.inside(it) }
    val left = asked.count { it.cx < x }
    return minOf(left, asked.size - left) < 0.2 * asked.size
}

/** A column rule runs on past the question and is not well inside the hint. */
internal fun isColumnRule(
    sheet: Sheet,
    pieces: List<Blob>,
): Boolean {
    val hint = sheet.hintBox
    val x = pieces.map { it.cx }.sorted()[pieces.size / 2]
    val top = pieces.minOf { it.y }
    val bottom = pieces.maxOf { it.y + it.h }
    // a long dashed line with little beyond it is how books separate columns, even where it stops early
    val separator = pieces.size >= 4 && bottom - top >= 0.6 * hint.h && edgesTheHint(sheet, x)
    val deep = x > hint.x + 0.15 * hint.w && x < hint.x + 0.85 * hint.w
    val past = top < hint.y - 0.5 * sheet.em || bottom > hint.y + hint.h + 0.5 * sheet.em
    val through = bottom - top >= 0.75 * sheet.height || (past && bottom - top >= 0.9 * hint.h)
    // a line wholly beside the hint cannot cut off anything that was pointed at
    val outside = x < hint.x || x > hint.x + hint.w
    return outside || separator || (!deep && through)
}

/** A horizontal rule is page furniture only when it leaves the hint and nothing of the hint lies under it. */
internal fun isFurniture(
    sheet: Sheet,
    rule: List<Blob>,
): Boolean {
    val hint = sheet.hintBox
    val left = rule.minOf { it.x }
    val right = rule.maxOf { it.x + it.w }
    val level = rule.maxOf { it.cy }
    val leaves = left < hint.x - sheet.em || right > hint.x + hint.w + sheet.em
    // a dashed rule low in the hint with nothing under it is the foot of the page
    val foot = rule.size >= 5 && level > hint.y + 0.85 * hint.h
    return (leaves || foot) &&
        sheet.letters.none {
            it.w < 2.5 * it.h && it.cy > level + sheet.em && it.cx > left && it.cx < right && sheet.inside(it)
        }
}

/** A dashed rule along the top of the hint with nothing of the question above it is the head of the page. */
internal fun isHead(
    sheet: Sheet,
    rule: List<Blob>,
): Boolean {
    val level = rule.maxOf { it.cy }
    val top = rule.size >= 5 && level < sheet.hintBox.y + 0.15 * sheet.hintBox.h
    // a question number stands at the left of the question; marks further right belong to the frame itself
    val left = minOf(rule.minOf { it.x }.toDouble(), sheet.hintBox.x + 0.25 * sheet.hintBox.w)
    // print just above and left of the rule is a question number over a graph grid, not a page header
    return top &&
        (sheet.letters + sheet.figures).none {
            val number = it.cx < left && it.cy < level - 0.5 * sheet.em
            (number || it.cy < level - 2 * sheet.em) && sheet.inside(it)
        }
}
