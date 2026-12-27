// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.block

import com.yanlisdefteri.imaging.text.Blob
import kotlin.math.abs

/** Page furniture: [barriers] are x positions of vertical rules, [dashes] rules of any kind, [dashed] their pieces. */
class Junk(
    val barriers: List<Double>,
    val dashes: Set<Blob>,
    val dashed: List<Blob>,
    // ruled or dashed lines that are not page furniture: they are drawn on the question
    val drawn: List<List<Blob>>,
    // the level of the dashed rule under the page head; whatever lies above it is not the question's
    val head: Double,
) {
    /** The x range between the column rules that enclose [column]. */
    fun walls(column: Column): ClosedFloatingPointRange<Double> {
        val left = barriers.filter { it < column.left }.maxOrNull() ?: -1.0
        val right = barriers.filter { it > column.right }.minOrNull() ?: Double.MAX_VALUE
        return left..right
    }

    /** Specks touching a horizontal dashed rule are its frayed ends. */
    fun besideRule(
        mark: Blob,
        em: Double,
    ): Boolean =
        dashed.any {
            it.w > it.h && mark.x < it.x + it.w + em && it.x < mark.x + mark.w + em && abs(mark.cy - it.cy) < em
        }
}

private fun overlapsRow(
    a: Blob,
    b: Blob,
): Boolean = a.y < b.y + b.h && b.y < a.y + a.h

private fun overlapsColumn(
    a: Blob,
    b: Blob,
): Boolean = a.x < b.x + b.w && b.x < a.x + a.w

private fun alone(
    mark: Blob,
    others: List<Blob>,
    reach: Double,
): Boolean =
    others.none {
        it !== mark && it.area > 12 && it.h < 3 * mark.h && overlapsRow(it, mark) &&
            it.x < mark.x + mark.w + reach && mark.x < it.x + it.w + reach
    }

/** Groups marks whose [key] values chain together within [step]. */
internal fun grouped(
    marks: List<Blob>,
    step: Double,
    key: (Blob) -> Double,
): List<List<Blob>> {
    val out = ArrayList<MutableList<Blob>>()
    for (mark in marks.sortedBy(key)) {
        val last = out.lastOrNull()
        if (last != null && key(mark) - key(last.last()) <= step) last.add(mark) else out.add(mutableListOf(mark))
    }
    return out
}

private fun verticalDashes(sheet: Sheet): List<List<Blob>> {
    val em = sheet.em
    val dashes = sheet.marks.filter { it.h >= 2.5 * it.w && it.h > 0.3 * em && it.h < 3 * em && alone(it, sheet.marks, 0.7 * em) }
    // a dashed line is mostly line; stray strokes of the print behind the leaf are mostly gap
    return grouped(dashes, 0.6 * em) { it.cx }.filter { group ->
        group.size >= 4 && spread(group) > 6 * em && group.sumOf { it.h } > 0.3 * spread(group)
    }
}

private fun spread(group: List<Blob>): Int = group.maxOf { it.y + it.h } - group.minOf { it.y }

/** Dashed or solid horizontal rules: thin pieces in one band with no letters between them. */
private fun horizontalRules(sheet: Sheet): List<List<Blob>> {
    val em = sheet.em
    val flat = sheet.marks.filter { it.w >= 2.5 * it.h && it.w > 0.5 * em && it.h < 0.6 * em }
    val others = sheet.letters.filter { it.w < 2.5 * it.h }
    val bands = grouped(flat, 0.4 * em) { it.cy }
    val dashed =
        bands.filter { band ->
            val from = band.minOf { it.x }
            val to = band.maxOf { it.x + it.w }
            val level = band.map { it.cy }.average()
            val between = others.filter { it.x + it.w > from && it.x < to }
            band.size >= 5 && to - from > 12 * em && between.count { overlaps(it, level, band) } <= band.size / 5
        }
    return dashed
}

/** A thin line; its box grows with the tilt left after flattening, so thickness is taken from its ink. */
internal fun isThinLine(
    mark: Blob,
    em: Double,
): Boolean = mark.area < 0.35 * em * mark.w && mark.h < 0.8 * em + 0.05 * mark.w

private fun overlaps(
    letter: Blob,
    level: Double,
    band: List<Blob>,
): Boolean = letter.y < level && letter.y + letter.h > level && band.none { overlapsColumn(it, letter) }

fun junkOf(sheet: Sheet): Junk {
    val upright = verticalDashes(sheet).filter { isColumnRule(sheet, it) }
    val solid =
        sheet.marks
            .filter { it.h > 6 * sheet.em && it.w < it.h / 6 }
            .map { listOf(it) }
            .filter { isColumnRule(sheet, it) }
    val folds = sheet.folds.filter { partsPages(sheet, it) }.map { it.cx }
    val barriers = (upright + solid).map { group -> group.map { it.cx }.sorted()[group.size / 2] } + folds
    val rules = horizontalRules(sheet)
    val (heads, below) = rules.partition { isHead(sheet, it) }
    val (level, drawn) = below.partition { isFurniture(sheet, it) }
    val dashed = upright.flatten() + (heads + level).flatten()
    val solidRules = sheet.marks.filter { it.w > 12 * sheet.em && isThinLine(it, sheet.em) }
    val (ruled, segments) = solidRules.partition { isFurniture(sheet, listOf(it)) }
    val head = heads.maxOfOrNull { rule -> rule.maxOf { it.cy } } ?: 0.0
    return Junk(barriers, (dashed + solid.flatten() + ruled).toSet(), dashed, drawn + segments.map { listOf(it) }, head)
}
