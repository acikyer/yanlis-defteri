// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.solve

import kotlin.math.abs

private fun eliminate(
    m: Array<DoubleArray>,
    col: Int,
) {
    for (r in col + 1 until m.size) {
        val factor = m[r][col] / m[col][col]
        for (c in col..m.size) m[r][c] -= factor * m[col][c]
    }
}

/** Gaussian elimination with partial pivoting; null when the system is singular. */
fun solveLinear(
    a: Array<DoubleArray>,
    b: DoubleArray,
): DoubleArray? {
    val n = b.size
    val m = Array(n) { r -> DoubleArray(n + 1) { c -> if (c < n) a[r][c] else b[r] } }
    for (col in 0 until n) {
        val pivot = (col until n).maxBy { abs(m[it][col]) }
        if (abs(m[pivot][col]) < 1e-12) return null
        m[col] = m[pivot].also { m[pivot] = m[col] }
        eliminate(m, col)
    }
    val x = DoubleArray(n)
    for (r in n - 1 downTo 0) {
        var sum = m[r][n]
        for (c in r + 1 until n) sum -= m[r][c] * x[c]
        x[r] = sum / m[r][r]
    }
    return x
}

/** Weighted polynomial least squares; coefficients from the constant term upwards. */
fun polyfit(
    x: DoubleArray,
    y: DoubleArray,
    degree: Int,
    weights: DoubleArray? = null,
): DoubleArray? {
    val n = degree + 1
    val a = Array(n) { DoubleArray(n) }
    val b = DoubleArray(n)
    val powers = DoubleArray(n)
    for (i in x.indices) {
        val w = weights?.get(i) ?: 1.0
        var p = 1.0
        for (k in 0 until n) {
            powers[k] = p
            p *= x[i]
        }
        for (r in 0 until n) {
            b[r] += w * w * powers[r] * y[i]
            for (c in 0 until n) a[r][c] += w * w * powers[r] * powers[c]
        }
    }
    return solveLinear(a, b)
}

fun polyval(
    c: DoubleArray,
    x: Double,
): Double {
    var out = 0.0
    for (k in c.indices.reversed()) out = out * x + c[k]
    return out
}
