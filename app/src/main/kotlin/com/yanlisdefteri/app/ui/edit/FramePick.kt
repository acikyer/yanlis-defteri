package com.yanlisdefteri.app.ui.edit

import androidx.compose.ui.geometry.Offset
import kotlin.math.hypot

internal data class Grab(
    val key: Int,
    val corner: Corner?,
)

/** Piksel cinsinden köşe tutma uzaklığı, en küçük dokunma boyu ve tuval ölçüsü. */
internal data class TouchLimits(
    val reach: Float,
    val minTarget: Float,
    val width: Float,
    val height: Float,
)

/** Önce seçili çerçevenin köşeleri, sonra içine dokunulan, o da yoksa dokunma alanına girilen en yakın çerçeve. */
internal fun grabAt(
    point: Offset,
    frames: List<Pair<Int, CropBox>>,
    selected: Int,
    limits: TouchLimits,
): Grab? {
    val own = frames.firstOrNull { it.first == selected }
    val corner = own?.let { cornerAt(point.x, point.y, it.second, limits.reach) }
    if (own != null && corner != null) return Grab(own.first, corner)
    val inside = frames.filter { it.second.contains(point) }
    val hit = pickFrame(inside, own) { it.second } ?: nearest(point, frames, limits)
    return hit?.let { Grab(it.first, null) }
}

private fun nearest(
    point: Offset,
    frames: List<Pair<Int, CropBox>>,
    limits: TouchLimits,
): Pair<Int, CropBox>? =
    frames
        .filter { it.second.reachable(limits.minTarget, limits.width, limits.height).contains(point) }
        .minWithOrNull(
            compareBy<Pair<Int, CropBox>> { it.second.distanceTo(point) }
                .thenBy {
                    hypot(
                        point.x - (it.second.left + it.second.right) / 2,
                        point.y - (it.second.top + it.second.bottom) / 2,
                    )
                },
        )

private fun CropBox.contains(point: Offset): Boolean = point.x in left..right && point.y in top..bottom

private fun CropBox.distanceTo(point: Offset): Float =
    hypot(maxOf(left - point.x, 0f, point.x - right), maxOf(top - point.y, 0f, point.y - bottom))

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

/** En az `min` boyutunda, ortalanmış ve 0..`width` x 0..`height` içinde kalan dokunma kutusu. */
fun CropBox.reachable(
    min: Float,
    width: Float,
    height: Float,
): CropBox {
    val w = maxOf(this.width, min).coerceAtMost(width)
    val h = maxOf(this.height, min).coerceAtMost(height)
    val x = ((left + right - w) / 2).coerceIn(0f, width - w)
    val y = ((top + bottom - h) / 2).coerceIn(0f, height - h)
    return CropBox(x, y, x + w, y + h)
}
