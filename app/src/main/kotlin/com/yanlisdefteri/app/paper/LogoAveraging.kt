package com.yanlisdefteri.app.paper

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.util.Log
import java.io.IOException
import java.io.InputStream
import kotlin.math.max
import kotlin.math.min

private const val TAG = "PaperLogo"

// Aynı anda bellekte duran kaynak piksel sayısının üst sınırı.
private const val STRIP_PIXELS = 2_000_000
private const val OPAQUE = 255L
private const val ALPHA = 24
private const val RED = 16
private const val GREEN = 8
private const val BYTE = 0xFF

/**
 * Görseli şerit şerit açıp [factor] × [factor] pikselin ortalamasını alır; piksel atlanmadığı için
 * ince çizgiler kaybolmaz. Bölge çözücü biçimi açamıyorsa null.
 */
@Suppress("DEPRECATION") // Yeni newInstance API 31 ister; en düşük sürüm 26.
internal fun decodeAveraged(
    input: InputStream,
    factor: Int,
): Bitmap? {
    val decoder =
        try {
            BitmapRegionDecoder.newInstance(input, false)
        } catch (e: IOException) {
            Log.w(TAG, "Logo bölge bölge açılamıyor", e)
            null
        } ?: return null
    return try {
        average(decoder, factor)
    } finally {
        decoder.recycle()
    }
}

private fun average(
    decoder: BitmapRegionDecoder,
    factor: Int,
): Bitmap? {
    val width = (decoder.width + factor - 1) / factor
    val height = (decoder.height + factor - 1) / factor
    val pixels = IntArray(width * height)
    val stripRows = factor * max(1, STRIP_PIXELS / decoder.width / factor)
    for (top in 0 until decoder.height step stripRows) {
        val region = Rect(0, top, decoder.width, min(top + stripRows, decoder.height))
        val strip = decoder.decodeRegion(region, BitmapFactory.Options()) ?: return null
        averageStrip(strip, factor, pixels, top / factor * width)
        strip.recycle()
    }
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}

private fun averageStrip(
    strip: Bitmap,
    factor: Int,
    target: IntArray,
    offset: Int,
) {
    val width = (strip.width + factor - 1) / factor
    val source = IntArray(strip.width * factor)
    for (row in 0 until (strip.height + factor - 1) / factor) {
        val rows = min(factor, strip.height - row * factor)
        strip.getPixels(source, 0, strip.width, 0, row * factor, strip.width, rows)
        for (column in 0 until width) {
            val columns = min(factor, strip.width - column * factor)
            target[offset + row * width + column] = blockColor(source, strip.width, column * factor, columns, rows)
        }
    }
}

// Saydam piksellerin rengi ortalamayı karartmasın diye renkler saydamlıkla ağırlanır.
private fun blockColor(
    source: IntArray,
    stride: Int,
    left: Int,
    columns: Int,
    rows: Int,
): Int {
    var alpha = 0L
    var red = 0L
    var green = 0L
    var blue = 0L
    for (y in 0 until rows) {
        for (x in left until left + columns) {
            val color = source[y * stride + x]
            val weight = (color ushr ALPHA).toLong()
            alpha += weight
            red += weight * (color shr RED and BYTE)
            green += weight * (color shr GREEN and BYTE)
            blue += weight * (color and BYTE)
        }
    }
    if (alpha == 0L) return 0
    val opacity = min(OPAQUE, alpha / (columns * rows)).toInt()
    return (opacity shl ALPHA) or
        ((red / alpha).toInt() shl RED) or
        ((green / alpha).toInt() shl GREEN) or
        (blue / alpha).toInt()
}
