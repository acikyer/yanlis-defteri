package com.yanlisdefteri.app.ui.edit

private fun CropBox.holds(other: CropBox): Boolean =
    left <= other.left && top <= other.top && right >= other.right && bottom >= other.bottom

/** Dokunuşu içeren çerçevelerden seçili olan; yalnız tümüyle içindeki daha küçük çerçeve onun önüne geçer. */
fun <T> pickFrame(
    hits: List<T>,
    selected: T?,
    box: (T) -> CropBox,
): T? {
    val smallestFirst = hits.sortedBy { box(it).width * box(it).height }
    if (selected == null || selected !in hits) return smallestFirst.firstOrNull()
    val own = box(selected)
    return smallestFirst.firstOrNull { own.holds(box(it)) && !box(it).holds(own) } ?: selected
}
