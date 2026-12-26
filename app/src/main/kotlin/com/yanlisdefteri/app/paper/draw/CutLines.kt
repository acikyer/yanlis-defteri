package com.yanlisdefteri.app.paper.draw

import com.yanlisdefteri.core.sheet.RectMm
import kotlin.math.roundToLong

private const val STEPS_PER_MM = 100.0

/** Komşu kartların ortak kenarı tek parçaya indirilir; üst üste binen kesikler düz çizgiye dönmez. */
internal fun cutLines(cards: List<RectMm>): List<RectMm> {
    val across = cards.flatMap { listOf(it.y to (it.x to it.right), it.bottom to (it.x to it.right)) }
    val down = cards.flatMap { listOf(it.x to (it.y to it.bottom), it.right to (it.y to it.bottom)) }
    return merged(across).map { (y, span) -> RectMm(span.first, y, span.second - span.first, 0.0) } +
        merged(down).map { (x, span) -> RectMm(x, span.first, 0.0, span.second - span.first) }
}

private fun merged(edges: List<Pair<Double, Pair<Double, Double>>>): List<Pair<Double, Pair<Double, Double>>> =
    edges.groupBy { (at, _) -> (at * STEPS_PER_MM).roundToLong() }.values.flatMap { sameLine ->
        val spans = mutableListOf<Pair<Double, Double>>()
        for ((_, span) in sameLine.sortedBy { it.second.first }) {
            val last = spans.lastOrNull()
            if (last != null && span.first <= last.second + 1 / STEPS_PER_MM) {
                spans[spans.lastIndex] = last.first to maxOf(last.second, span.second)
            } else {
                spans.add(span)
            }
        }
        spans.map { sameLine.first().first to it }
    }
