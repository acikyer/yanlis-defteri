package com.yanlisdefteri.imaging.block

import com.yanlisdefteri.imaging.text.Blob

/** Gap, in text heights, above which two rows belong to different blocks. */
internal const val BLOCK_GAP = 4.5

private class Band(
    val items: MutableList<Blob>,
    var bottom: Int,
)

/** Items grouped into blocks; a hanging question number always starts a new one. */
internal fun blocksOf(
    items: List<Blob>,
    gap: Double,
    numbers: List<Blob>,
): List<List<Blob>> {
    val blocks = ArrayList<Band>()
    for (item in items.sortedBy { it.y }) {
        val last = blocks.lastOrNull()
        val numbered = last != null && item.y >= last.bottom && numbers.any { it.y < item.y + item.h && item.y < it.y + it.h }
        if (last == null || item.y - last.bottom > gap || numbered) {
            blocks.add(Band(mutableListOf(item), item.y + item.h))
        } else {
            last.items.add(item)
            last.bottom = maxOf(last.bottom, item.y + item.h)
        }
    }
    return blocks.map { it.items }
}

internal fun rowsOf(items: List<Blob>): List<List<Blob>> = blocksOf(items, 0.0, emptyList())
