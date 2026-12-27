package com.yanlisdefteri.app.gallery

import kotlin.math.sqrt

private const val TILE = 64

// Bundan düz karolar boş zemin ya da sensör gürültüsüdür.
private const val MIN_INK_DEVIATION = 10.0
private const val INKED_FRACTION = 5
private const val BLUR_VARIANCE = 250.0
private const val NEIGHBOURS = 4

/** Gri görselde en yazılı karoların Laplace varyansına bakar; yazı yoksa bulanık demez. */
object BlurMeter {
    fun isBlurry(
        gray: IntArray,
        width: Int,
        height: Int,
    ): Boolean {
        require(gray.size == width * height) { "Boyut uyuşmuyor" }
        val inked = mutableListOf<Pair<Double, Double>>()
        for (top in 0 until height step TILE) {
            for (left in 0 until width step TILE) {
                val tile = Tile(left, top, minOf(left + TILE, width), minOf(top + TILE, height))
                val deviation = sqrt(variance(tile) { x, y -> gray[y * width + x] })
                if (deviation >= MIN_INK_DEVIATION) inked += deviation to sharpness(gray, width, height, tile)
            }
        }
        if (inked.isEmpty()) return false
        val scores =
            inked
                .sortedByDescending { it.first }
                .take(maxOf(1, inked.size / INKED_FRACTION))
                .map { it.second }
                .sorted()
        return scores[scores.size / 2] < BLUR_VARIANCE
    }

    private fun sharpness(
        gray: IntArray,
        width: Int,
        height: Int,
        tile: Tile,
    ): Double {
        // Laplace dört komşu ister; görselin en dış sırası atlanır.
        val inner =
            Tile(
                maxOf(tile.left, 1),
                maxOf(tile.top, 1),
                minOf(tile.right, width - 1),
                minOf(tile.bottom, height - 1),
            )
        return variance(inner) { x, y ->
            val i = y * width + x
            gray[i - 1] + gray[i + 1] + gray[i - width] + gray[i + width] - NEIGHBOURS * gray[i]
        }
    }

    private inline fun variance(
        tile: Tile,
        value: (Int, Int) -> Int,
    ): Double {
        var sum = 0.0
        var squares = 0.0
        var count = 0
        for (y in tile.top until tile.bottom) {
            for (x in tile.left until tile.right) {
                val v = value(x, y)
                sum += v
                squares += v.toDouble() * v
                count++
            }
        }
        if (count == 0) return 0.0
        val mean = sum / count
        return squares / count - mean * mean
    }

    private data class Tile(
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int,
    )
}
