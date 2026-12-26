package com.yanlisdefteri.core.geometry

import com.yanlisdefteri.core.edit.NormPoint
import com.yanlisdefteri.core.edit.NormRect
import kotlin.math.atan2

/** 0..1 koordinatları saat yönünde çeyrek dönüş kadar çevirir. */
object QuarterTurn {
    private const val QUARTERS = 4
    private const val HALF = 2
    private const val COUNTER = 3

    fun point(
        point: NormPoint,
        turns: Int,
    ): NormPoint =
        when (Math.floorMod(turns, QUARTERS)) {
            1 -> NormPoint(1 - point.y, point.x)
            HALF -> NormPoint(1 - point.x, 1 - point.y)
            COUNTER -> NormPoint(point.y, 1 - point.x)
            else -> point
        }

    fun box(
        box: NormRect,
        turns: Int,
    ): NormRect {
        if (Math.floorMod(turns, QUARTERS) == 0) return box
        val a = point(NormPoint(box.left, box.top), turns)
        val b = point(NormPoint(box.right, box.bottom), turns)
        return NormRect(minOf(a.x, b.x), minOf(a.y, b.y), maxOf(a.x, b.x), maxOf(a.y, b.y))
    }

    /** Dönünce ilk köşe değiştiği için sıra yeniden kurulur. */
    fun corners(
        corners: List<NormPoint>,
        turns: Int,
    ): List<NormPoint> = if (Math.floorMod(turns, QUARTERS) == 0) corners else clockwise(corners.map { point(it, turns) })

    /** Sol üstten başlayıp saat yönünde sıralar. */
    fun clockwise(points: List<NormPoint>): List<NormPoint> {
        if (points.isEmpty()) return points
        val cx = points.map { it.x }.average()
        val cy = points.map { it.y }.average()
        val around = points.sortedBy { atan2(it.y - cy, it.x - cx) }
        val first = around.indices.minBy { around[it].x + around[it].y }
        return around.drop(first) + around.take(first)
    }
}
