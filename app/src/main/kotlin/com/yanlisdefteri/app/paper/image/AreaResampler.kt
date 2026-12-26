package com.yanlisdefteri.app.paper.image

import kotlin.math.ceil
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
    checkpoint: Checkpoint = {},
): Raster {
    val columns = Spans(sourceWidth, width)
    val yScale = sourceHeight.toFloat() / height
    val pixels = IntArray(width * height)
    val line = IntArray(sourceWidth)
    val reduced = FloatArray(width * CHANNELS)
    val sums = FloatArray(width * CHANNELS)
    var loaded = -1
    for (y in 0 until height) {
        checkpoint.atRow(y)
        sums.fill(0f)
        val top = y * yScale
        val bottom = min((y + 1) * yScale, sourceHeight.toFloat())
        var row = floor(top).toInt()
        while (row < bottom && row < sourceHeight) {
            if (row != loaded) {
                source.read(row, line)
                columns.reduce(line, reduced)
                loaded = row
            }
            val weight = min(bottom, row + 1f) - maxOf(top, row.toFloat())
            for (index in sums.indices) sums[index] += reduced[index] * weight
            row++
        }
        val area = columns.scale * (bottom - top)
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

/** Her hedef sütunun kaynakta kapladığı sütunlar ve payları; bir kez hesaplanır. */
private class Spans(
    sourceWidth: Int,
    private val width: Int,
) {
    val scale = sourceWidth.toFloat() / width
    private val stride = ceil(scale).toInt() + 1
    private val first = IntArray(width)
    private val count = IntArray(width)
    private val parts = FloatArray(width * stride)

    init {
        for (x in 0 until width) {
            val left = x * scale
            val right = min((x + 1) * scale, sourceWidth.toFloat())
            first[x] = floor(left).toInt()
            var column = first[x]
            while (column < right && column < sourceWidth && count[x] < stride) {
                parts[x * stride + count[x]] = min(right, column + 1f) - maxOf(left, column.toFloat())
                count[x]++
                column++
            }
        }
    }

    fun reduce(
        line: IntArray,
        target: FloatArray,
    ) {
        for (x in 0 until width) {
            var red = 0f
            var green = 0f
            var blue = 0f
            for (step in 0 until count[x]) {
                val color = line[first[x] + step]
                val part = parts[x * stride + step]
                red += red(color) * part
                green += green(color) * part
                blue += blue(color) * part
            }
            target[x * CHANNELS] = red
            target[x * CHANNELS + 1] = green
            target[x * CHANNELS + 2] = blue
        }
    }
}
