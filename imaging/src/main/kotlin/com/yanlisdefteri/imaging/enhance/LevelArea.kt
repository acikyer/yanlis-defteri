// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.enhance

import org.opencv.core.Rect
import kotlin.math.abs

private const val NARROWEST = 0.2

// below this width, in letters, a few specks of faded print can look alike by chance
private const val TINY = 0.45
private const val SOLID = 0.7
private const val RANK_GAP = 7
private const val UNLIKE = 2

internal class LevelArea(
    val id: Int,
    val box: Rect,
    val wide: Boolean,
    val ranked: Boolean = false,
)

/** The level areas that can be fills: the [LevelArea.wide] ones, and small solid ones that come in ranks. */
internal fun shapesOf(
    table: IntArray,
    letter: Double,
    printed: (Int) -> Boolean,
): List<LevelArea> {
    val all =
        (1 until table.size / 5).mapNotNull { id ->
            val box = Rect(table[5 * id], table[5 * id + 1], table[5 * id + 2], table[5 * id + 3])
            val area = table[5 * id + 4]
            // the blurred step around a fill is not level, which would leave a small square under the size
            val rim = if (minOf(box.width, box.height) >= letter) 4 * (box.width + box.height + 4) else 0
            val wide = area + rim >= 4 * letter * letter
            // rounded corners take a pixel or two, which is much of the smallest square
            val solid = area >= SOLID * box.width * box.height - 1.5
            if ((wide || solid) && minOf(box.width, box.height) >= NARROWEST * letter) LevelArea(id, box, wide) else null
        }
    val ranked = groupsOf(all.map { it.box }).filter { group -> isRank(group.map { all[it] }, letter, printed) }.flatten().toSet()
    return all.mapIndexed { i, area -> LevelArea(area.id, area.box, area.wide, i in ranked) }.filter { it.wide || it.ranked }
}

private fun isRank(
    group: List<LevelArea>,
    letter: Double,
    printed: (Int) -> Boolean,
): Boolean {
    if (group.size < 3 || group.size >= 5) return group.size >= 5
    val tiny = group.any { minOf(it.box.width, it.box.height) < TINY * letter }
    return !tiny || group.all { printed(it.id) }
}

/** The [boxes] by row or grid of alikes, in which counted squares stand and blurred words do not. */
private fun groupsOf(boxes: List<Rect>): List<Set<Int>> {
    val placed = HashSet<Int>()
    return boxes.indices.mapNotNull { start ->
        if (start in placed) return@mapNotNull null
        val group = linkedSetOf(start)
        val open = ArrayDeque(group)
        while (open.isNotEmpty()) {
            val box = boxes[open.removeFirst()]
            open += boxes.indices.filter { alikeAndNear(box, boxes[it]) && group.add(it) }
        }
        placed += group
        group
    }
}

private fun alikeAndNear(
    a: Rect,
    b: Rect,
): Boolean {
    if (a === b || abs(a.width - b.width) > UNLIKE || abs(a.height - b.height) > UNLIKE) return false
    val across = abs(a.x - b.x) - a.width
    val down = abs(a.y - b.y) - a.height
    // the step around each takes about two pixels on either side
    return maxOf(across, down) <= RANK_GAP && minOf(across, down) < 0
}
