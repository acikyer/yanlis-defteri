package com.yanlisdefteri.app.gallery

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.core.graphics.scale
import com.yanlisdefteri.app.ui.image.decodePhoto
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val MEASURE_SIDE = 1024
private const val RED_WEIGHT = 299
private const val GREEN_WEIGHT = 587
private const val BLUE_WEIGHT = 114
private const val WEIGHT_TOTAL = 1000

interface SharpnessCheck {
    /** Görsel açılamazsa null döner. */
    suspend fun isBlurry(uri: Uri): Boolean?
}

class PhotoSharpnessCheck(
    context: Context,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : SharpnessCheck {
    private val context = context.applicationContext

    override suspend fun isBlurry(uri: Uri): Boolean? =
        withContext(io) {
            val decoded = decodePhoto(context, uri, MEASURE_SIDE) ?: return@withContext null
            ensureActive()
            val bitmap = shrink(decoded)
            val width = bitmap.width
            val height = bitmap.height
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            bitmap.recycle()
            for (i in pixels.indices) pixels[i] = luminance(pixels[i])
            ensureActive()
            BlurMeter.isBlurry(pixels, width, height)
        }

    // Eşik sabit bir ölçeğe göre; her fotoğraf aynı uzun kenarda ölçülür.
    private fun shrink(bitmap: Bitmap): Bitmap {
        val side = maxOf(bitmap.width, bitmap.height)
        if (side <= MEASURE_SIDE) return bitmap
        val scale = MEASURE_SIDE.toFloat() / side
        val width = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val height = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        val small = bitmap.scale(width, height)
        bitmap.recycle()
        return small
    }

    private fun luminance(color: Int): Int =
        (Color.red(color) * RED_WEIGHT + Color.green(color) * GREEN_WEIGHT + Color.blue(color) * BLUE_WEIGHT) / WEIGHT_TOTAL
}
