package com.yanlisdefteri.app.camera

import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val MAX_SKEW = 30
private const val COARSE_STEP = 2
private const val SKEW_SAMPLES = 6000

/** Yazı noktalarını satırların en keskin ayrıldığı eksene döndürüp [bins] içinde sayar. */
internal class Projection {
    var bins = IntArray(0)
        private set
    var offset = 0
        private set
    private var cosine = 1f
    private var sine = 0f

    /** Eğimi (saat yönünde artı) bulur; [bins] o eğime göre dolu kalır. */
    fun align(
        ink: InkPoints,
        width: Int,
        height: Int,
    ): Int {
        offset = width + height
        if (bins.size != offset * 2) bins = IntArray(offset * 2)
        val skew = estimateSkew(ink)
        turn(skew)
        fill(ink, 1)
        return skew
    }

    fun column(
        x: Int,
        y: Int,
    ): Int = (x * cosine + y * sine).roundToInt()

    fun row(
        x: Int,
        y: Int,
    ): Int = (y * cosine - x * sine).roundToInt()

    fun point(
        column: Float,
        row: Float,
    ) = FramePoint(column * cosine - row * sine, column * sine + row * cosine)

    private fun turn(degrees: Int) {
        val radians = Math.toRadians(degrees.toDouble())
        cosine = cos(radians).toFloat()
        sine = sin(radians).toFloat()
    }

    private fun fill(
        ink: InkPoints,
        step: Int,
    ) {
        bins.fill(0)
        for (i in 0 until ink.size step step) bins[row(ink.xs[i], ink.ys[i]) + offset]++
    }

    private fun sharpness(
        ink: InkPoints,
        degrees: Int,
    ): Long {
        turn(degrees)
        fill(ink, maxOf(1, ink.size / SKEW_SAMPLES))
        var score = 0L
        for (count in bins) score += count.toLong() * count
        return score
    }

    private fun estimateSkew(ink: InkPoints): Int {
        var best = 0
        var bestScore = sharpness(ink, 0)

        fun consider(degrees: Int) {
            val score = sharpness(ink, degrees)
            if (score > bestScore) {
                best = degrees
                bestScore = score
            }
        }
        for (degrees in -MAX_SKEW..MAX_SKEW step COARSE_STEP) consider(degrees)
        val coarse = best
        consider(coarse - 1)
        consider(coarse + 1)
        return best
    }
}
