// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.enhance

import kotlin.math.abs
import kotlin.math.hypot

private const val EVENNESS = 0.18
private const val LIKENESS = 2.5

internal class Mark(
    val id: Int,
    val x: Double,
    val y: Double,
    val area: Int,
)

private fun alike(
    a: Mark,
    b: Mark,
): Boolean = a.area <= LIKENESS * b.area && b.area <= LIKENESS * a.area

/** The mark that mirrors [other] through [middle], if there is one. */
private fun opposite(
    middle: Mark,
    other: Mark,
    near: List<Mark>,
): Mark? {
    val x = 2 * middle.x - other.x
    val y = 2 * middle.y - other.y
    val slack = maxOf(2.0, EVENNESS * hypot(other.x - middle.x, other.y - middle.y))
    return near.firstOrNull { it !== other && alike(middle, it) && hypot(it.x - x, it.y - y) <= slack }
}

/** Ids of marks standing in an evenly spaced row: dashed lines and dot leaders, which dust never forms. */
internal fun evenRows(
    marks: List<Mark>,
    reach: Double,
): Set<Int> {
    val sorted = marks.sortedBy { it.x }
    val found = HashSet<Int>()
    var from = 0
    for (middle in sorted) {
        while (sorted[from].x < middle.x - reach) from++
        val near = ArrayList<Mark>()
        var at = from
        while (at < sorted.size && sorted[at].x <= middle.x + reach) {
            val other = sorted[at++]
            if (other !== middle && abs(other.y - middle.y) <= reach) near.add(other)
        }
        for (other in near) {
            if (!alike(middle, other)) continue
            val mirrored = opposite(middle, other, near) ?: continue
            found.add(middle.id)
            found.add(other.id)
            found.add(mirrored.id)
        }
    }
    return found
}
