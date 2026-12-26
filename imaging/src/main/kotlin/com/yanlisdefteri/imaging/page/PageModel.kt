// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.page

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

private const val FULL_FRAME_DIAGONAL = 43.267
private const val TABLE = 1201
private const val SPAN = 1.5
private const val STEP = 2 * SPAN / (TABLE - 1)

/** Pinhole view of a curled page; params are rotation (3), origin ray (2), curl x^2 onwards. */
class PageModel(
    val width: Int,
    val height: Int,
    focal35mm: Double,
) {
    val focal = focal35mm / FULL_FRAME_DIAGONAL * hypot(width.toDouble(), height.toDouble())
    private val centerX = width / 2.0
    private val centerY = height / 2.0

    /** A model bound to one parameter vector, with its arc-length table. */
    inner class Pose(
        val params: DoubleArray,
        private val from: Double = -SPAN,
        private val to: Double = SPAN,
    ) {
        private val r = rodrigues(params[0], params[1], params[2])
        private val curl = params.copyOfRange(5, params.size)
        private val arc = arcTable()

        /** Outside the text that shaped it the curl continues straight, so blank borders cannot fold. */
        private fun z(x: Double): Double {
            val edge = x.coerceIn(from, to)
            return polynomial(edge) + polynomialSlope(edge) * (x - edge)
        }

        private fun slope(x: Double): Double = polynomialSlope(x.coerceIn(from, to))

        private fun polynomial(x: Double): Double {
            var out = 0.0
            var p = x * x
            for (a in curl) {
                out += a * p
                p *= x
            }
            return out
        }

        private fun polynomialSlope(x: Double): Double {
            var out = 0.0
            var p = x
            for (i in curl.indices) {
                out += curl[i] * (i + 2) * p
                p *= x
            }
            return out
        }

        private fun arcTable(): DoubleArray {
            val out = DoubleArray(TABLE)
            var previous = lengthDensity(slope(-SPAN))
            for (i in 1 until TABLE) {
                val next = lengthDensity(slope(-SPAN + i * STEP))
                out[i] = out[i - 1] + (previous + next) / 2 * STEP
                previous = next
            }
            val middle = out[TABLE / 2]
            for (i in out.indices) out[i] -= middle
            return out
        }

        private fun arcAt(x: Double): Double {
            val pos = ((x + SPAN) / STEP).coerceIn(0.0, TABLE - 1.0)
            val i = minOf(pos.toInt(), TABLE - 2)
            return arc[i] + (arc[i + 1] - arc[i]) * (pos - i)
        }

        /** Flat x of the page point with arc coordinate [u]. */
        fun flatX(u: Double): Double {
            var low = 0
            var high = TABLE - 1
            while (high - low > 1) {
                val mid = (low + high) / 2
                if (arc[mid] <= u) low = mid else high = mid
            }
            val t = ((u - arc[low]) / (arc[high] - arc[low])).coerceIn(0.0, 1.0)
            return -SPAN + (low + t) * STEP
        }

        /** Image pixel to page (u, v); out[2] receives the ray depth. */
        fun inverse(
            px: Double,
            py: Double,
            out: DoubleArray,
        ) {
            val rx = (px - centerX) / focal
            val ry = (py - centerY) / focal
            val dx = rx * r[0] + ry * r[3] + r[6]
            val dy = rx * r[1] + ry * r[4] + r[7]
            val dz = rx * r[2] + ry * r[5] + r[8]
            val ox = -(params[3] * r[0] + params[4] * r[3] + r[6])
            val oy = -(params[3] * r[1] + params[4] * r[4] + r[7])
            val oz = -(params[3] * r[2] + params[4] * r[5] + r[8])
            var t = -oz / dz
            var iteration = 0
            while (iteration++ < 12) {
                val x = ox + t * dx
                val g = oz + t * dz - z(x)
                var dg = dz - slope(x) * dx
                if (abs(dg) < 0.15) dg = 0.15 * sign(dg + 1e-12)
                val step = (g / dg).coerceIn(-0.3, 0.3)
                t -= step
                if (abs(step) < 1e-7) break
            }
            out[0] = arcAt(ox + t * dx)
            out[1] = oy + t * dy
            out[2] = t
        }

        /** Page (u, v) to image pixel. */
        fun forward(
            u: Double,
            v: Double,
            out: DoubleArray,
        ) {
            val x = flatX(u)
            val h = z(x)
            val px = r[0] * x + r[1] * v + r[2] * h + params[3]
            val py = r[3] * x + r[4] * v + r[5] * h + params[4]
            val pz = r[6] * x + r[7] * v + r[8] * h + 1
            out[0] = px / pz * focal + centerX
            out[1] = py / pz * focal + centerY
        }
    }
}

private fun lengthDensity(slope: Double): Double = sqrt(1 + minOf(slope * slope, 25.0))

private fun rodrigues(
    x: Double,
    y: Double,
    z: Double,
): DoubleArray {
    val angle = sqrt(x * x + y * y + z * z)
    if (angle < 1e-12) return doubleArrayOf(1.0, -z, y, z, 1.0, -x, -y, x, 1.0)
    val a = x / angle
    val b = y / angle
    val c = z / angle
    val s = sin(angle)
    val k = cos(angle)
    val m = 1 - k
    return doubleArrayOf(
        k + a * a * m,
        a * b * m - c * s,
        a * c * m + b * s,
        b * a * m + c * s,
        k + b * b * m,
        b * c * m - a * s,
        c * a * m - b * s,
        c * b * m + a * s,
        k + c * c * m,
    )
}
