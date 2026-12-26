package com.yanlisdefteri.app.paper.image

import kotlin.math.abs

private const val WHITE = 0xFFFFFF
private const val MAX_LEVEL = 255
private const val ROUNDING = 0.5f

// Bundan koyu pikseller çizgi sayılır ve hiç değiştirilmez.
private const val LIGHT_FLOOR = 225
private const val SIMILAR = 10
private const val SIMILAR_CHROMA = 6
private const val REACH = 3
private const val KEPT_ROWS = REACH + 1

// Komşuluk ortalaması bu aralıkta yumuşakça kâğıt sayılır; soluk kutular altında kalır.
private const val LEVEL_FROM = 243f
private const val LEVEL_TO = 247f
private const val MEAN_CHROMA_FROM = 5f
private const val MEAN_CHROMA_TO = 9f
private const val OWN_CHROMA_FROM = 14f
private const val OWN_CHROMA_TO = 22f

private const val STRONG_CHROMA = 48
private const val STRONG_SHARE = 0.0002

// Küçük bir kırmızı nokta büyük görselde paya takılmaz; bir karoda toplanan canlı piksel de renktir.
private const val TILE = 32
private const val TILE_STRONG = 100
private const val MILD_CHROMA = 8
private const val MILD_SHARE = 0.005

/** Kâğıt zeminindeki açık gürültüyü beyazlatır; soluk kutuları ve açık ince çizgileri korur. */
fun whitenPaper(
    raster: Raster,
    checkpoint: Checkpoint = {},
) {
    val originals = Originals(raster)
    for (y in 0 until raster.height) {
        checkpoint.atRow(y)
        originals.keep(y)
        for (x in 0 until raster.width) {
            val at = y * raster.width + x
            val color = raster.pixels[at]
            if (color != WHITE && lowest(color) >= LIGHT_FLOOR) {
                raster.pixels[at] = towardsWhite(color, paperWeight(originals, x, y, color))
            }
        }
    }
}

/** Yerinde yazıldığı için komşuluk, üst satırların saklanan asıllarından okunur. */
private class Originals(
    private val raster: Raster,
) {
    private val kept = Array(KEPT_ROWS) { IntArray(raster.width) }
    private var current = 0

    fun keep(row: Int) {
        current = row
        raster.pixels.copyInto(kept[row % KEPT_ROWS], 0, row * raster.width, (row + 1) * raster.width)
    }

    fun at(
        x: Int,
        y: Int,
    ): Int {
        val column = x.coerceIn(0, raster.width - 1)
        val row = y.coerceIn(0, raster.height - 1)
        return if (row > current) raster.pixels[row * raster.width + column] else kept[row % KEPT_ROWS][column]
    }
}

private fun paperWeight(
    originals: Originals,
    x: Int,
    y: Int,
    color: Int,
): Float {
    var count = 0
    var level = 0
    var tint = 0
    for (dy in -REACH..REACH step REACH) {
        for (dx in -REACH..REACH step REACH) {
            val near = originals.at(x + dx, y + dy)
            if (isAlike(near, color)) {
                count++
                level += lowest(near)
                tint += chroma(near)
            }
        }
    }
    return ramp(level.toFloat() / count, LEVEL_FROM, LEVEL_TO) *
        (1f - ramp(tint.toFloat() / count, MEAN_CHROMA_FROM, MEAN_CHROMA_TO)) *
        (1f - ramp(chroma(color).toFloat(), OWN_CHROMA_FROM, OWN_CHROMA_TO))
}

// Kutu kenarında yandaki kâğıt, kutunun ortalamasına karışmasın.
private fun isAlike(
    near: Int,
    color: Int,
): Boolean =
    lowest(near) >= LIGHT_FLOOR &&
        abs(lowest(near) - lowest(color)) <= SIMILAR &&
        abs(chroma(near) - chroma(color)) <= SIMILAR_CHROMA

private fun ramp(
    value: Float,
    from: Float,
    to: Float,
): Float = ((value - from) / (to - from)).coerceIn(0f, 1f)

private fun towardsWhite(
    color: Int,
    weight: Float,
): Int {
    val lift = { part: Int -> part + ((MAX_LEVEL - part) * weight + ROUNDING).toInt() }
    return rgb(lift(red(color)), lift(green(color)), lift(blue(color)))
}

private fun lowest(color: Int): Int = minOf(red(color), green(color), blue(color))

/** Küçük ama canlı işaretler (kırmızı kalem) de, soluk renkli kutular da renk sayılır. */
fun hasRealColor(raster: Raster): Boolean {
    var strong = 0
    var mild = 0
    val tiles = TileCounts(raster.width)
    for (index in raster.pixels.indices) {
        val value = chroma(raster.pixels[index])
        if (value >= MILD_CHROMA) mild++
        if (value > STRONG_CHROMA) {
            strong++
            if (tiles.add(index) >= TILE_STRONG) return true
        }
    }
    return strong > raster.pixels.size * STRONG_SHARE || mild > raster.pixels.size * MILD_SHARE
}

/** Yalnız içinde bulunulan karo sırasının sayaçları tutulur. */
private class TileCounts(
    private val width: Int,
) {
    private val counts = IntArray(width / TILE + 1)
    private var band = 0

    fun add(index: Int): Int {
        val row = index / width / TILE
        if (row != band) {
            counts.fill(0)
            band = row
        }
        return ++counts[index % width / TILE]
    }
}
