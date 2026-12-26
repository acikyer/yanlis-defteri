package com.yanlisdefteri.app.scan

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

private const val PAPER = 225
private const val INK = 30
private const val SAMPLES = 3

/** Kâğıt üzerinde tek bir kod; [centreX], [centreY] kare pikselidir, [tilt] dikeyde kısalma oranıdır. */
class PlacedCode(
    val content: String,
    val centreX: Float,
    val centreY: Float,
    val side: Float,
    val degrees: Float = 0f,
    val tilt: Float = 1f,
) {
    private val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 0))
    private val cosine = cos(Math.toRadians(degrees.toDouble())).toFloat()
    private val sine = sin(Math.toRadians(degrees.toDouble())).toFloat()

    /** Hızlı eleme: nokta kodu çevreleyen dairede mi. */
    fun mayCover(
        x: Int,
        y: Int,
    ): Boolean = hypot(x - centreX, y - centreY) <= side

    fun isInk(
        x: Float,
        y: Float,
    ): Boolean {
        val dx = x - centreX
        val dy = (y - centreY) / tilt
        val column = floor(((dx * cosine + dy * sine) / side + 0.5f) * matrix.width).toInt()
        val row = floor(((-dx * sine + dy * cosine) / side + 0.5f) * matrix.height).toInt()
        return column in 0 until matrix.width && row in 0 until matrix.height && matrix[column, row]
    }

    /** Sol üstten saat yönünde gerçek dış köşeler. */
    fun corners(): List<Pair<Float, Float>> =
        listOf(-1 to -1, 1 to -1, 1 to 1, -1 to 1).map { (a, b) ->
            val x = a * side / 2
            val y = b * side / 2
            centreX + x * cosine - y * sine to centreY + (x * sine + y * cosine) * tilt
        }
}

fun frameOf(
    vararg codes: PlacedCode,
    width: Int = 1280,
    height: Int = 960,
    rowStride: Int = width,
    rotationDegrees: Int = 0,
    crop: FrameCrop = FrameCrop(0, 0, width, height),
    noise: Int = 0,
    blur: Boolean = false,
    seed: Int = 7,
): LuminanceFrame {
    val random = Random(seed)
    val sharp = IntArray(width * height) { shade(codes.asList(), it % width, it / width) }
    val shades = if (blur) blurred(sharp, width) else sharp
    // Son satırda dolgu baytı olmaması gerçek kamera düzlemlerinde görülür.
    val data = ByteArray(rowStride * (height - 1) + width) { 99 }
    for (index in 0 until width * height) {
        val x = index % width
        val y = index / width
        val grain = if (noise == 0) 0 else random.nextInt(-noise, noise + 1)
        data[y * rowStride + x] = (shades[index] + grain).coerceIn(0, 255).toByte()
    }
    return LuminanceFrame(data, width, height, rowStride, rotationDegrees, crop)
}

/** 3x3 ortalama; hafif odak kaçıklığını taklit eder. */
private fun blurred(
    pixels: IntArray,
    width: Int,
): IntArray =
    IntArray(pixels.size) { index ->
        var sum = 0
        for (dy in -1..1) {
            for (dx in -1..1) {
                sum += pixels[(index + dy * width + dx).coerceIn(0, pixels.size - 1)]
            }
        }
        sum / 9
    }

private fun shade(
    codes: List<PlacedCode>,
    x: Int,
    y: Int,
): Int {
    if (codes.none { it.mayCover(x, y) }) return PAPER
    val ink =
        (0 until SAMPLES * SAMPLES).count { sample ->
            val sx = x + (sample % SAMPLES + 0.5f) / SAMPLES
            val sy = y + (sample / SAMPLES + 0.5f) / SAMPLES
            codes.any { it.isInk(sx, sy) }
        }
    return PAPER - (PAPER - INK) * ink / (SAMPLES * SAMPLES)
}
