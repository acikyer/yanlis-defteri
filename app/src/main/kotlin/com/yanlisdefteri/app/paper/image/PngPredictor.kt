package com.yanlisdefteri.app.paper.image

import com.yanlisdefteri.app.paper.pdf.deflate
import kotlin.math.abs

private const val FILTER_COUNT = 5
private const val SUB = 1
private const val UP = 2
private const val AVERAGE = 3
private const val PAETH = 4
private const val BYTE_MASK = 0xFF

/** Paketlenmiş satırlar: [rows] * [rowBytes] bayt. */
class Samples(
    val data: ByteArray,
    val rowBytes: Int,
    val rows: Int,
    /** PNG süzgeçlerinin "soldaki piksel" uzaklığı, bayt olarak. */
    val pixelBytes: Int,
)

/** Uyarlamalı ve süzgeçsiz PNG kodlamalarını dener, küçük olan sıkıştırmayı döner. */
fun compressWithPredictor(samples: Samples): ByteArray {
    val adaptive = deflate(filterRows(samples, adaptive = true))
    val plain = deflate(filterRows(samples, adaptive = false))
    return if (plain.size < adaptive.size) plain else adaptive
}

private fun filterRows(
    samples: Samples,
    adaptive: Boolean,
): ByteArray {
    val stride = samples.rowBytes + 1
    val result = ByteArray(stride * samples.rows)
    val candidate = ByteArray(samples.rowBytes)
    for (row in 0 until samples.rows) {
        var best = Long.MAX_VALUE
        val filters = if (adaptive) 0 until FILTER_COUNT else 0..0
        for (filter in filters) {
            val cost = applyFilter(samples, row, filter, candidate)
            if (cost < best) {
                best = cost
                result[row * stride] = filter.toByte()
                candidate.copyInto(result, row * stride + 1)
            }
        }
    }
    return result
}

private fun applyFilter(
    samples: Samples,
    row: Int,
    filter: Int,
    target: ByteArray,
): Long {
    var cost = 0L
    val start = row * samples.rowBytes
    for (column in 0 until samples.rowBytes) {
        val hasLeft = column >= samples.pixelBytes
        val left = if (hasLeft) unsigned(samples, start + column - samples.pixelBytes) else 0
        val up = if (row > 0) unsigned(samples, start + column - samples.rowBytes) else 0
        val corner =
            if (row > 0 && hasLeft) unsigned(samples, start + column - samples.rowBytes - samples.pixelBytes) else 0
        val value = (unsigned(samples, start + column) - predict(filter, left, up, corner)).toByte()
        target[column] = value
        cost += abs(value.toInt())
    }
    return cost
}

private fun unsigned(
    samples: Samples,
    index: Int,
): Int = samples.data[index].toInt() and BYTE_MASK

private fun predict(
    filter: Int,
    left: Int,
    up: Int,
    corner: Int,
): Int =
    when (filter) {
        SUB -> left
        UP -> up
        AVERAGE -> (left + up) / 2
        PAETH -> paeth(left, up, corner)
        else -> 0
    }

private fun paeth(
    left: Int,
    up: Int,
    corner: Int,
): Int {
    val base = left + up - corner
    val toLeft = abs(base - left)
    val toUp = abs(base - up)
    val toCorner = abs(base - corner)
    return when {
        toLeft <= toUp && toLeft <= toCorner -> left
        toUp <= toCorner -> up
        else -> corner
    }
}
