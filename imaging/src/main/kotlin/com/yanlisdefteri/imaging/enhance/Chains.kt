// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.enhance

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

private const val EVENNESS = 0.18
private const val LIKENESS = 2.5
private const val SPACING = 10.0
private const val CROWD = 10

internal class Mark(
    val id: Int,
    val x: Double,
    val y: Double,
    val area: Int,
    // printed fully black, as the dots of an ellipsis are
    val solid: Boolean,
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

/** A row has few marks around it; the grain of a texture has many, and some of them line up by chance. */
private fun lonely(
    middle: Mark,
    other: Mark,
    near: List<Mark>,
): Boolean {
    val step = hypot(other.x - middle.x, other.y - middle.y)
    if (step > SPACING * sqrt(middle.area.toDouble())) return false
    return near.count { hypot(it.x - middle.x, it.y - middle.y) <= 2.5 * step } <= CROWD
}

/** The third mark that makes [middle] and [other] part of a row, if the three are enough to be sure of one. */
private fun third(
    middle: Mark,
    other: Mark,
    near: List<Mark>,
    all: List<Mark>,
): Mark? {
    val mirrored = if (alike(middle, other) && lonely(middle, other, near)) opposite(middle, other, near) else null
    if (mirrored == null) return null
    // three marks can line up by chance, so anything but a printed ellipsis needs a fourth
    val level = abs(other.y - middle.y) <= 0.2 * abs(other.x - middle.x)
    val ellipsis = level && middle.solid && other.solid && mirrored.solid
    val longer = opposite(other, middle, all) != null || opposite(mirrored, middle, all) != null
    return mirrored.takeIf { ellipsis || longer }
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
            val mirrored = third(middle, other, near, sorted) ?: continue
            found.add(middle.id)
            found.add(other.id)
            found.add(mirrored.id)
        }
    }
    return found
}
