// Sayılar görüntü işleme eşikleridir; kullanıldıkları hesabın yanında okunur.
@file:Suppress("MagicNumber")

package com.yanlisdefteri.imaging.page

import kotlin.math.abs

private const val SANITY_STEPS = 6

/** Rejects wild bends: the mapping must round-trip and keep its orientation over the region. */
fun isSane(solution: PageSolution): Boolean {
    val pose = solution.pose()
    val region = solution.region
    val delta = 4 / solution.unitScale
    val bounded = solution.params.drop(5).all { it.isFinite() && abs(it) <= 8 }
    return bounded &&
        (0..SANITY_STEPS).all { i ->
            (0..SANITY_STEPS).all { j ->
                val x = region.x + region.width * i / SANITY_STEPS.toDouble()
                val y = region.y + region.height * j / SANITY_STEPS.toDouble()
                keepsShape(pose, x, y, delta)
            }
        }
}

private fun keepsShape(
    pose: PageModel.Pose,
    x: Double,
    y: Double,
    delta: Double,
): Boolean {
    val page = DoubleArray(3)
    val here = DoubleArray(2)
    val right = DoubleArray(2)
    val down = DoubleArray(2)
    pose.inverse(x, y, page)
    pose.forward(page[0], page[1], here)
    pose.forward(page[0] + delta, page[1], right)
    pose.forward(page[0], page[1] + delta, down)
    val ax = (right[0] - here[0]) / 4
    val ay = (right[1] - here[1]) / 4
    val bx = (down[0] - here[0]) / 4
    val by = (down[1] - here[1]) / 4
    val roundTrip = abs(here[0] - x) < 3 && abs(here[1] - y) < 3
    return roundTrip && ax * by - ay * bx in 0.2..4.0 && ax >= 0.35 && by >= 0.35
}
