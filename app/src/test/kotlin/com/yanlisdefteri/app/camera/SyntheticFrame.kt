package com.yanlisdefteri.app.camera

import kotlin.math.cos
import kotlin.math.sin

/** Kodla çizilmiş dik kare: satırlar harf benzeri kısa dikey çizgilerden oluşur. */
class SyntheticFrame(
    val width: Int = 480,
    val height: Int = 640,
    paper: Int = 210,
) {
    val pixels = ByteArray(width * height) { paper.toByte() }

    fun text(
        lines: Int,
        top: Int,
        left: Int = 80,
        right: Int = 400,
        pitch: Int = 24,
        glyph: Int = 10,
        ink: Int = 30,
        degrees: Int = 0,
    ): SyntheticFrame {
        val radians = Math.toRadians(degrees.toDouble())
        val cosine = cos(radians)
        val sine = sin(radians)
        val centerX = (left + right) / 2.0
        val centerY = top + lines * pitch / 2.0
        for (y in 0 until height) {
            for (x in 0 until width) {
                val column = (x - centerX) * cosine + (y - centerY) * sine + centerX
                val row = (y - centerY) * cosine - (x - centerX) * sine + centerY
                if (column < left || column >= right || row < top) continue
                val inLine = (row - top).toInt()
                val letter = (column - left).toInt()
                // Her yedinci harf boşluk bırakır, satır kelimelere ayrılır.
                val stroke = letter % 4 < 2 && (letter / 4) % 7 != 6
                if (inLine / pitch < lines && inLine % pitch < glyph && stroke) set(x, y, ink)
            }
        }
        return this
    }

    fun fill(
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
        value: Int,
    ): SyntheticFrame {
        for (y in top until bottom) {
            for (x in left until right) set(x, y, value)
        }
        return this
    }

    private fun set(
        x: Int,
        y: Int,
        value: Int,
    ) {
        pixels[y * width + x] = value.toByte()
    }
}

fun FrameAnalyzer.analyze(
    frame: SyntheticFrame,
    captureLongSide: Int = 4000,
): FrameReport = analyze(LumaPlane(frame.pixels, frame.width, frame.height, frame.width, 0), captureLongSide)
