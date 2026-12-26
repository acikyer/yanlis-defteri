package com.yanlisdefteri.app.paper.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import java.io.Closeable
import java.io.IOException

private const val STRIP_ROWS = 1024
private const val OPAQUE = 255
private const val ALPHA_SHIFT = 24
private const val COLOR_MASK = 0xFFFFFF

/** Görseli tam çözünürlükte, şerit şerit açar; inSampleSize piksel atlayıp ince çizgileri yok ederdi. */
internal class StripRows(
    path: String,
) : RowSource,
    Closeable {
    // Tek yollu newInstance API 31 ister.
    @Suppress("DEPRECATION")
    private val decoder: BitmapRegionDecoder =
        BitmapRegionDecoder.newInstance(path, false) ?: throw IOException("Görsel çözücü açılamadı")
    private var strip: Bitmap? = null
    private var top = 0

    override fun read(
        row: Int,
        target: IntArray,
    ) {
        val bitmap = strip?.takeIf { row >= top && row < top + it.height } ?: decode(row)
        bitmap.getPixels(target, 0, bitmap.width, 0, row - top, bitmap.width, 1)
        for (index in target.indices) target[index] = onWhite(target[index])
    }

    private fun decode(row: Int): Bitmap {
        release()
        top = row
        val area = Rect(0, row, decoder.width, minOf(row + STRIP_ROWS, decoder.height))
        val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        val bitmap = decoder.decodeRegion(area, options) ?: throw IOException("Görsel şeridi açılamadı")
        strip = bitmap
        return bitmap
    }

    private fun release() {
        strip?.recycle()
        strip = null
    }

    override fun close() {
        release()
        decoder.recycle()
    }
}

private fun onWhite(argb: Int): Int {
    val alpha = argb ushr ALPHA_SHIFT
    if (alpha == OPAQUE) return argb and COLOR_MASK
    val blend = { part: Int -> (part * alpha + OPAQUE * (OPAQUE - alpha)) / OPAQUE }
    return rgb(blend(red(argb)), blend(green(argb)), blend(blue(argb)))
}
