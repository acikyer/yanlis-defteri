package com.yanlisdefteri.app.ui.edit

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.hypot

const val MIN_BOX = 0.08f
private const val WIDE_BOX = 0.6f
private const val LEFT_COLUMN_END = 0.55f
private const val RIGHT_COLUMN_START = 0.45f
private const val SEARCH_STEPS = 20
private const val WIDE_NEW = 0.8f
private const val HALF_NEW = 0.45f
private const val SMALL_NEW = 0.4f
private const val TALL_NEW = 0.2f
private const val SHORT_NEW = 0.12f
private const val CENTRE_SHARE = 3
private const val CENTRE_LEFT = 0.25f
private const val CENTRE_TOP = 0.4f
private const val CASCADE_STEP = 0.04f
private const val CASCADE_COUNT = 6

/** Fotoğrafa göre 0..1 arasında kenarlar. */
@Serializable
data class CropBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

enum class Corner { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }

fun CropBox.moved(
    dx: Float,
    dy: Float,
): CropBox {
    val x = dx.coerceIn(-left, (1f - right).coerceAtLeast(-left))
    val y = dy.coerceIn(-top, (1f - bottom).coerceAtLeast(-top))
    return CropBox(left + x, top + y, right + x, bottom + y)
}

fun CropBox.resized(
    corner: Corner,
    dx: Float,
    dy: Float,
): CropBox {
    val movesLeft = corner == Corner.TOP_LEFT || corner == Corner.BOTTOM_LEFT
    val movesTop = corner == Corner.TOP_LEFT || corner == Corner.TOP_RIGHT
    return CropBox(
        left = if (movesLeft) (left + dx).coerceIn(0f, (right - MIN_BOX).coerceAtLeast(0f)) else left,
        top = if (movesTop) (top + dy).coerceIn(0f, (bottom - MIN_BOX).coerceAtLeast(0f)) else top,
        right = if (movesLeft) right else (right + dx).coerceIn((left + MIN_BOX).coerceAtMost(1f), 1f),
        bottom = if (movesTop) bottom else (bottom + dy).coerceIn((top + MIN_BOX).coerceAtMost(1f), 1f),
    )
}

/** Eksi değer küçültür; kenarlar iki yana eşit açılır. */
fun CropBox.grown(
    dx: Float,
    dy: Float = dx,
): CropBox {
    val w = (width + 2 * dx).coerceIn(MIN_BOX, 1f)
    val h = (height + 2 * dy).coerceIn(MIN_BOX, 1f)
    val x = ((left + right - w) / 2).coerceIn(0f, 1f - w)
    val y = ((top + bottom - h) / 2).coerceIn(0f, 1f - h)
    return CropBox(x, y, x + w, y + h)
}

private fun CropBox.overlaps(other: CropBox): Boolean =
    left < other.right && other.left < right && top < other.bottom && other.top < bottom

private val NewBoxSizes = listOf(WIDE_NEW to TALL_NEW, HALF_NEW to TALL_NEW, SMALL_NEW to SHORT_NEW)

/** Boş yer yoksa ortaya, öncekilerin üstüne tam binmeyecek şekilde kaydırarak koyar. */
fun freeBox(taken: List<CropBox>): CropBox {
    for ((width, height) in NewBoxSizes) {
        val spot = firstFreeSpot(width, height, taken)
        if (spot != null) return spot
    }
    return cascaded(taken)
}

private fun cascaded(taken: List<CropBox>): CropBox {
    val centre = CropBox(CENTRE_LEFT, CENTRE_TOP, 1 - CENTRE_LEFT, 1 - CENTRE_TOP)
    val offsets = (0..CASCADE_COUNT) + (-1 downTo -CASCADE_COUNT)
    return offsets
        .asSequence()
        .map { centre.moved(it * CASCADE_STEP, it * CASCADE_STEP) }
        .firstOrNull { box ->
            taken.none { abs(it.left - box.left) < CASCADE_STEP / 2 && abs(it.top - box.top) < CASCADE_STEP / 2 }
        }
        ?: centre
}

private fun firstFreeSpot(
    width: Float,
    height: Float,
    taken: List<CropBox>,
): CropBox? {
    val steps = 0..SEARCH_STEPS
    return steps
        .asSequence()
        .flatMap { row -> steps.asSequence().map { column -> row to column } }
        .map { (row, column) ->
            val x = (1f - width) * column / SEARCH_STEPS
            val y = (1f - height) * row / SEARCH_STEPS
            CropBox(x, y, x + width, y + height)
        }.firstOrNull { box -> taken.none { it.overlaps(box) } }
}

/** Yukarıdan aşağı; iki sütunda geniş çerçeveler arasındaki her bölümde önce sol sütun. */
fun <T> readingOrder(
    items: List<T>,
    box: (T) -> CropBox,
): List<T> {
    val byTop = items.sortedWith(compareBy<T> { box(it).top }.thenBy { box(it).left })
    val result = mutableListOf<T>()
    val band = mutableListOf<T>()
    byTop.forEach { item ->
        if (box(item).width > WIDE_BOX) {
            result += columnOrder(band, box)
            result += item
            band.clear()
        } else {
            band += item
        }
    }
    return result + columnOrder(band, box)
}

private fun <T> columnOrder(
    band: List<T>,
    box: (T) -> CropBox,
): List<T> {
    val (left, rest) = band.partition { box(it).right <= LEFT_COLUMN_END }
    val (right, other) = rest.partition { box(it).left >= RIGHT_COLUMN_START }
    val twoColumns = left.isNotEmpty() && right.isNotEmpty() && other.isEmpty()
    return if (twoColumns) left + right else band.toList()
}

/** `frame` ve dokunuş aynı birimde; köşeden uzaksa null. Küçük çerçevede ortası taşımaya kalır. */
fun cornerAt(
    x: Float,
    y: Float,
    frame: CropBox,
    reach: Float,
): Corner? {
    val inside = x in frame.left..frame.right && y in frame.top..frame.bottom
    val limit = if (inside) minOf(reach, minOf(abs(frame.width), abs(frame.height)) / CENTRE_SHARE) else reach
    // Küçük çerçevenin hemen dışında, ortaya daha yakın dokunuş köşe sayılmaz.
    val toCentre = hypot(x - (frame.left + frame.right) / 2, y - (frame.top + frame.bottom) / 2)
    val corners =
        listOf(
            Corner.TOP_LEFT to hypot(x - frame.left, y - frame.top),
            Corner.TOP_RIGHT to hypot(x - frame.right, y - frame.top),
            Corner.BOTTOM_LEFT to hypot(x - frame.left, y - frame.bottom),
            Corner.BOTTOM_RIGHT to hypot(x - frame.right, y - frame.bottom),
        )
    return corners.filter { it.second <= limit && it.second < toCentre }.minByOrNull { it.second }?.first
}
