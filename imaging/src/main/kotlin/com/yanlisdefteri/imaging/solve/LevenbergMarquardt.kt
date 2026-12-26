// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.solve

import kotlin.math.abs
import kotlin.math.sqrt

private const val MAX_LAMBDA = 1e7

/** Small dense Levenberg-Marquardt with soft-L1 loss and a forward-difference Jacobian. */
class LevenbergMarquardt(
    private val residuals: (DoubleArray) -> DoubleArray,
    private val scale: Double = 1.5,
    private val maxIterations: Int = 40,
) {
    private fun cost(r: DoubleArray): Double {
        var sum = 0.0
        for (v in r) {
            val z = v / scale * (v / scale)
            sum += if (z < 1e-8) z else 2 * (sqrt(1 + z) - 1)
        }
        return if (sum.isNaN()) Double.MAX_VALUE else sum
    }

    private fun jacobian(
        p: DoubleArray,
        r: DoubleArray,
    ): Array<DoubleArray> =
        Array(p.size) { k ->
            val step = 1e-6 * maxOf(1.0, abs(p[k]))
            val moved = p.copyOf()
            moved[k] += step
            val other = residuals(moved)
            DoubleArray(r.size) { i -> (other[i] - r[i]) / step }
        }

    private fun step(
        j: Array<DoubleArray>,
        r: DoubleArray,
        lambda: Double,
    ): DoubleArray? {
        val n = j.size
        val weights = DoubleArray(r.size) { i -> 1 / sqrt(1 + r[i] / scale * (r[i] / scale)) }
        val a = Array(n) { DoubleArray(n) }
        val g = DoubleArray(n)
        for (row in 0 until n) {
            for (col in 0..row) {
                var sum = 0.0
                for (i in r.indices) sum += weights[i] * j[row][i] * j[col][i]
                a[row][col] = sum
                a[col][row] = sum
            }
            for (i in r.indices) g[row] -= weights[i] * j[row][i] * r[i]
        }
        for (d in 0 until n) a[d][d] += lambda * maxOf(a[d][d], 1e-6)
        return solveLinear(a, g)
    }

    private class State(
        val params: DoubleArray,
        val residuals: DoubleArray,
        val cost: Double,
    )

    private fun stateAt(params: DoubleArray): State {
        val r = residuals(params)
        return State(params, r, cost(r))
    }

    /** One accepted step with growing damping, or null when nothing improves any more. */
    private fun advance(
        state: State,
        lambda: Double,
    ): Pair<State, Double>? {
        val j = jacobian(state.params, state.residuals)
        var damping = lambda
        var improved: State? = null
        while (improved == null && damping < MAX_LAMBDA) {
            improved = better(state, j, damping)
            damping = if (improved != null) maxOf(damping / 5, 1e-7) else damping * 8
        }
        return improved?.let { it to damping }
    }

    fun solve(start: DoubleArray): DoubleArray {
        var state = stateAt(start.copyOf())
        var lambda = 1e-3
        var iteration = 0
        var settled = false
        while (!settled && iteration++ < maxIterations) {
            val next = advance(state, lambda)
            settled = next == null || state.cost - next.first.cost < 1e-5 * next.first.cost
            if (next != null) {
                state = next.first
                lambda = next.second
            }
        }
        return state.params
    }

    private fun better(
        state: State,
        j: Array<DoubleArray>,
        lambda: Double,
    ): State? {
        val delta = step(j, state.residuals, lambda) ?: return null
        val next = stateAt(DoubleArray(delta.size) { state.params[it] + delta[it] })
        return next.takeIf { it.cost < state.cost }
    }
}
