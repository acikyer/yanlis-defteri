package com.yanlisdefteri.core.ai

import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.edit.NormPoint
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.core.geometry.QuarterTurn
import com.yanlisdefteri.core.text.TurkishText
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlin.math.abs
import kotlin.math.roundToInt

/** Yalnız tanınan komutları alır; sınır dışı değeri kırpar ya da atar. */
object CommandValidator {
    private const val SCALE = 1000.0
    private const val SLACK = 50.0
    private const val MIN_BOX = 20.0
    private const val MIN_PAGE_AREA = 0.1
    private const val SIDES = 4
    private const val LEFT = 0
    private const val TOP = 1
    private const val RIGHT = 2
    private const val BOTTOM = 3
    private const val QUARTER = 90
    private const val HALF_TURN = 180
    private const val QUARTERS = 4
    private const val MAX_LEVEL = 100

    // Motorun standart değerinin üstüne çıkan basamaklar; "yok" standardın kendisidir.
    private const val LIGHT_STEP = 10
    private const val MEDIUM_STEP = 20
    private const val STRONG_STEP = 30
    private const val TONE_FACTOR = 1.5

    private val standard = EditRecipe()

    private class Scale(
        val base: Int,
        factor: Double,
    ) {
        val words: Map<String, Int> =
            mapOf(
                "yok" to 0,
                "hafif" to LIGHT_STEP,
                "orta" to MEDIUM_STEP,
                "güçlü" to STRONG_STEP,
                "guclu" to STRONG_STEP,
            ).mapValues { (base + it.value * factor).toInt() }
    }

    private val shadowScale = Scale(standard.shadow, 1.0)
    private val contrastScale = Scale(standard.contrast, TONE_FACTOR)
    private val sharpnessScale = Scale(standard.sharpness, TONE_FACTOR)

    fun commands(source: JsonObject?): EditCommands {
        if (source == null) return EditCommands()
        val degrees = source["dondur"].asNumber()?.takeIf { abs(it) <= HALF_TURN }
        val quarter = degrees?.let { (it / QUARTER).roundToInt() }
        val turns = quarter?.let { Math.floorMod(it, QUARTERS) }
        return EditCommands(
            quarterTurns = turns,
            fineRotation = if (degrees == null || quarter == null) 0.0 else degrees - quarter * QUARTER,
            shadow = level(source["golge"], shadowScale),
            contrast = level(source["kontrast"], contrastScale),
            sharpness = level(source["netlik"], sharpnessScale),
            corners = corners(source["koseler"])?.let { QuarterTurn.corners(it, turns ?: 0) },
        )
    }

    private fun level(
        value: JsonElement?,
        scale: Scale,
    ): Int? {
        value.asNumber()?.let { return it.roundToInt().coerceIn(scale.base, MAX_LEVEL) }
        return value.asText()?.let { scale.words[TurkishText.matchKey(it)] }
    }

    /** [sol, üst, sağ, alt], 0..1000. */
    fun box(
        value: JsonElement?,
        quarterTurns: Int,
    ): NormRect? {
        val items = value.asArray()
        val edges = items.mapNotNull { inRange(it.asNumber()) }
        if (items.size != SIDES || edges.size != SIDES) return null
        val width = edges[RIGHT] - edges[LEFT]
        val height = edges[BOTTOM] - edges[TOP]
        return NormRect(norm(edges[LEFT]), norm(edges[TOP]), norm(edges[RIGHT]), norm(edges[BOTTOM]))
            .takeIf { width >= MIN_BOX && height >= MIN_BOX }
            ?.let { QuarterTurn.box(it, quarterTurns) }
    }

    private fun inRange(value: Double?): Double? {
        val tolerated = value?.takeIf { it >= -SLACK && it <= SCALE + SLACK }
        return tolerated?.coerceIn(0.0, SCALE)
    }

    private fun norm(value: Double): Double = value / SCALE

    private fun corners(value: JsonElement?): List<NormPoint>? {
        val points =
            value.asArray().mapNotNull { pair ->
                val xy = pair.asArray().map { inRange(it.asNumber()) }
                val x = xy.getOrNull(0)
                val y = xy.getOrNull(1)
                if (xy.size == 2 && x != null && y != null) NormPoint(norm(x), norm(y)) else null
            }
        if (points.size != SIDES || value.asArray().size != SIDES) return null
        val ordered = QuarterTurn.clockwise(points)
        return ordered.takeIf { isConvex(it) && area(it) >= MIN_PAGE_AREA }
    }

    private fun isConvex(p: List<NormPoint>): Boolean =
        p.indices.all { i ->
            val a = p[i]
            val b = p[(i + 1) % p.size]
            val c = p[(i + 2) % p.size]
            (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x) > 0
        }

    private fun area(p: List<NormPoint>): Double =
        abs(
            p.indices.sumOf { i ->
                val a = p[i]
                val b = p[(i + 1) % p.size]
                a.x * b.y - b.x * a.y
            },
        ) / 2
}
