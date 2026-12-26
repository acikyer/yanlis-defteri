package com.yanlisdefteri.app.paper.image

import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

private const val CHANNELS = 3

fun interface RowSource {
    fun read(
        row: Int,
        target: IntArray,
    )
}

/** Alan ortalamasıyla küçültür; ince çizgiler atlanmaz, yalnız oranınca açılır. */
fun shrinkByArea(
    source: RowSource,
    sourceWidth: Int,
    sourceHeight: Int,
    width: Int,
    height: Int,
): Raster {
    val xScale = sourceWidth.toFloat() / width
    val yScale = sourceHeight.toFloat() / height
    val pixels = IntArray(width * height)
    val line = IntArray(sourceWidth)
    val sums = FloatArray(width * CHANNELS)
    var loaded = -1
    for (y in 0 until height) {
        sums.fill(0f)
        val top = y * yScale
        val bottom = min((y + 1) * yScale, sourceHeight.toFloat())
        var row = floor(top).toInt()
        while (row < bottom && row < sourceHeight) {
            if (row != loaded) {
                source.read(row, line)
                loaded = row
            }
            addRow(line, xScale, min(bottom, row + 1f) - maxOf(top, row.toFloat()), sums)
            row++
        }
        val area = xScale * (bottom - top)
        for (x in 0 until width) {
            val at = x * CHANNELS
            pixels[y * width + x] =
                rgb(channel(sums[at], area), channel(sums[at + 1], area), channel(sums[at + 2], area))
        }
    }
    return Raster(width, height, pixels)
}

private fun channel(
    sum: Float,
    area: Float,
): Int = (sum / area).roundToInt().coerceIn(0, UByte.MAX_VALUE.toInt())

private fun addRow(
    line: IntArray,
    xScale: Float,
    weight: Float,
    sums: FloatArray,
) {
    for (x in 0 until sums.size / CHANNELS) {
        val left = x * xScale
        val right = min((x + 1) * xScale, line.size.toFloat())
        var column = floor(left).toInt()
        while (column < right && column < line.size) {
            val part = (min(right, column + 1f) - maxOf(left, column.toFloat())) * weight
            val color = line[column]
            sums[x * CHANNELS] += red(color) * part
            sums[x * CHANNELS + 1] += green(color) * part
            sums[x * CHANNELS + 2] += blue(color) * part
            column++
        }
    }
}
