package com.yanlisdefteri.imaging

import com.yanlisdefteri.imaging.solve.LevenbergMarquardt
import com.yanlisdefteri.imaging.solve.polyfit
import com.yanlisdefteri.imaging.solve.solveLinear
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.exp

class SolverTest {
    @Test
    fun linearSystemsAndPolynomialsAreSolved() {
        val a = arrayOf(doubleArrayOf(0.0, 2.0), doubleArrayOf(4.0, 1.0))
        assertArrayEquals(doubleArrayOf(1.0, 3.0), requireNotNull(solveLinear(a, doubleArrayOf(6.0, 7.0))), 1e-9)
        assertNull(solveLinear(arrayOf(doubleArrayOf(1.0, 1.0), doubleArrayOf(1.0, 1.0)), doubleArrayOf(1.0, 2.0)))
        val x = doubleArrayOf(0.0, 1.0, 2.0, 3.0)
        val y = DoubleArray(4) { 2 + 3 * x[it] * x[it] }
        assertArrayEquals(doubleArrayOf(2.0, 0.0, 3.0), requireNotNull(polyfit(x, y, 2)), 1e-6)
    }

    @Test
    fun robustFitIgnoresOutliers() {
        val x = DoubleArray(40) { it / 10.0 }
        val y = DoubleArray(40) { 2.0 * exp(-0.7 * x[it]) + if (it % 11 == 0) 5.0 else 0.0 }
        val solver = LevenbergMarquardt({ p -> DoubleArray(40) { (p[0] * exp(p[1] * x[it]) - y[it]) * 100 } }, 1.0)
        assertArrayEquals(doubleArrayOf(2.0, -0.7), solver.solve(doubleArrayOf(1.0, 0.0)), 0.02)
    }
}
