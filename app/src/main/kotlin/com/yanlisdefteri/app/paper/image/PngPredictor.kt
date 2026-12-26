package com.yanlisdefteri.app.paper.image

import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import kotlin.math.abs

private const val FILTER_COUNT = 5
private const val SUB = 1
private const val UP = 2
private const val AVERAGE = 3
private const val PAETH = 4
private const val BYTE_MASK = 0xFF

// En yüksek düzey birkaç yüzde kazanç için süreyi katlıyor.
private const val DEFLATE_LEVEL = 6

fun interface SampleRows {
    fun fill(
        row: Int,
        target: ByteArray,
    )
}

/** İstendikçe üretilen paketlenmiş satırlar; görüntünün ikinci bir kopyası tutulmaz. */
class Samples(
    val rowBytes: Int,
    val rows: Int,
    /** PNG süzgeçlerinin "soldaki piksel" uzaklığı, bayt olarak. */
    val pixelBytes: Int,
    /** false: paletli ve 4 bit görüntüde süzgeçsiz satır en iyi sonucu verir. */
    val adaptive: Boolean,
    val source: SampleRows,
)

/** Satırları PNG süzgecinden geçirip tek geçişte sıkıştırır. */
fun compressWithPredictor(
    samples: Samples,
    checkpoint: Checkpoint = {},
): ByteArray {
    val bytes = ByteArrayOutputStream()
    val deflater = Deflater(DEFLATE_LEVEL)
    try {
        DeflaterOutputStream(bytes, deflater).use { output ->
            val filter = RowFilter(samples)
            for (row in 0 until samples.rows) {
                checkpoint.atRow(row)
                output.write(filter.next(row))
            }
        }
    } finally {
        deflater.end()
    }
    return bytes.toByteArray()
}

private class RowFilter(
    private val samples: Samples,
) {
    private var current = ByteArray(samples.rowBytes)
    private var previous = ByteArray(samples.rowBytes)
    private var best = ByteArray(samples.rowBytes + 1)
    private var candidate = ByteArray(samples.rowBytes + 1)

    /** Süzgeç numarası ve süzülmüş satır; dönen dizi bir sonraki çağrıda yeniden kullanılır. */
    fun next(row: Int): ByteArray {
        samples.source.fill(row, current)
        var lowest = apply(0, best, Long.MAX_VALUE)
        if (samples.adaptive) {
            for (filter in 1 until FILTER_COUNT) {
                val cost = apply(filter, candidate, lowest)
                if (cost < lowest) {
                    lowest = cost
                    best = candidate.also { candidate = best }
                }
            }
        }
        current = previous.also { previous = current }
        return best
    }

    /** [limit] aşılınca bırakır; o süzgeç zaten seçilmeyecektir. */
    private fun apply(
        filter: Int,
        target: ByteArray,
        limit: Long,
    ): Long {
        target[0] = filter.toByte()
        var cost = 0L
        var column = 0
        while (column < current.size && cost < limit) {
            val inside = column >= samples.pixelBytes
            val left = if (inside) current[column - samples.pixelBytes].toInt() and BYTE_MASK else 0
            val up = previous[column].toInt() and BYTE_MASK
            val corner = if (inside) previous[column - samples.pixelBytes].toInt() and BYTE_MASK else 0
            val value = ((current[column].toInt() and BYTE_MASK) - predict(filter, left, up, corner)).toByte()
            target[column + 1] = value
            cost += abs(value.toInt())
            column++
        }
        return cost
    }
}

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
