// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.block

import com.yanlisdefteri.imaging.text.Blob

private const val ROW_GAP = 2.0
private const val STRAY_ROWS = 1
private const val HELD = 0.7
private const val FAR = 6.0
private const val SIDE = 0.08

/** Rows of a block that the hint misses, above and below it, and how many it holds. */
internal class Reach(
    val above: Int,
    val below: Int,
    val held: Int,
) {
    // more rows than a rough box would miss lie above or below the hint
    val overrun: Boolean get() = maxOf(above, below) > STRAY_ROWS

    // counted by rows, as the letters on the missed row depend on its wording and typeface
    val cutShort: Boolean get() = !overrun && held > 0 && held >= above + below
}

internal fun reachOf(
    sheet: Sheet,
    block: List<Blob>,
): Reach {
    val middle = sheet.hintBox.y + sheet.hintBox.h / 2.0
    val (held, rest) = rowsOf(block).partition { row -> row.count { sheet.inside(it) } * 2 >= row.size }
    // a row the hint edge runs through was boxed by the user, so it is not one the box missed
    val missed = rest.filter { row -> row.none { sheet.inside(it) } }
    val above = missed.count { it.first().cy < middle }
    return Reach(above, missed.size - above, held.size)
}

/** Whether a mark stands at the very side of the hint, where logos and edge strips run past several questions. */
private fun atSide(
    sheet: Sheet,
    mark: Blob,
): Boolean {
    val middle = mark.x + mark.w / 2.0 - sheet.hintBox.x
    return middle < SIDE * sheet.hintBox.w || middle > (1 - SIDE) * sheet.hintBox.w
}

private fun piecesOf(
    sheet: Sheet,
    marks: List<Blob>,
): List<List<Blob>> = blocksOf(marks, ROW_GAP * sheet.em, emptyList())

/** Print this far above a rough box ends the question before; one that follows below is told by its number. */
private fun strays(
    sheet: Sheet,
    marks: List<Blob>,
): Boolean =
    piecesOf(sheet, marks).any { piece ->
        piece.none { it.cy > sheet.hintBox.y + sheet.hintBox.h / 2.0 || sheet.deep(it, -FAR * sheet.em) }
    }

/** Cuts a block that runs well past the hint; what the hint does not hold and what stands at its side must not bridge the cut. */
internal fun separated(
    sheet: Sheet,
    block: List<Blob>,
    figures: Set<Blob>,
): List<List<Blob>> {
    val (loose, solid) = block.partition { (it in figures && sheet.held(it) <= HELD) || atSide(sheet, it) }
    if (solid.isEmpty() || !(reachOf(sheet, solid).overrun || strays(sheet, solid))) return listOf(block)
    val pieces = piecesOf(sheet, solid).map { it.toMutableList() }

    fun away(
        piece: List<Blob>,
        mark: Blob,
    ) = maxOf(piece.minOf { it.y } - mark.cy, mark.cy - piece.maxOf { it.y + it.h }, 0.0)
    // it stays with whatever it lies beside, so nothing is lost here
    loose.forEach { mark -> pieces.minBy { away(it, mark) }.add(mark) }
    return pieces
}
