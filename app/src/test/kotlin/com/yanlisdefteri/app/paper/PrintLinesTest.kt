package com.yanlisdefteri.app.paper

import android.graphics.Bitmap
import com.yanlisdefteri.app.paper.image.Raster
import com.yanlisdefteri.app.paper.image.loadForPrint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

private const val WIDTH = 2800
private const val HEIGHT = 1200

// 85 mm, 400 dpi: 1339 piksel.
private const val PRINTED_MM = 85f
private const val PRINTED_PX = 1339
private val POSITIONS = listOf(200, 401, 600, 801, 1000, 1101)

/** Uçtan uca: dosyadan basım boyutuna inerken tek piksellik çizgiler kaybolmaz. */
@RunWith(RobolectricTestRunner::class)
class PrintLinesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun lined(format: Bitmap.CompressFormat): File {
        val pixels = IntArray(WIDTH * HEIGHT) { -1 }
        POSITIONS.forEach { at ->
            // Dikey çizgiler üst yarıda, yatay çizgiler alt yarıda.
            for (y in 0 until HEIGHT / 2) pixels[y * WIDTH + at + 300] = 0xFF shl 24
            for (x in 0 until WIDTH) pixels[(HEIGHT / 2 + at / 3 + at % 2) * WIDTH + x] = 0xFF shl 24
        }
        val bitmap = Bitmap.createBitmap(pixels, WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val file = folder.newFile("lines.${format.name}")
        file.outputStream().use { bitmap.compress(format, 100, it) }
        bitmap.recycle()
        return file
    }

    private fun darkness(
        raster: Raster,
        indices: IntProgression,
    ): Int = indices.sumOf { 255 - (raster.pixels[it] and 0xFF) }

    private fun assertLinesSurvive(format: Bitmap.CompressFormat) {
        val raster = loadForPrint(lined(format), PRINTED_MM, "1")
        assertEquals(PRINTED_PX, raster.width)
        val scale = PRINTED_PX.toFloat() / WIDTH
        val expected = 255 * scale
        val across = 100
        val vertical =
            POSITIONS.map { at ->
                val x = ((at + 300.5f) * scale).toInt()
                darkness(raster, (across * raster.width + x - 2)..(across * raster.width + x + 2))
            }
        val horizontal =
            POSITIONS.map { at ->
                val y = ((HEIGHT / 2 + at / 3 + at % 2 + 0.5f) * scale).toInt()
                darkness(raster, ((y - 2) * raster.width + across)..((y + 2) * raster.width + across) step raster.width)
            }
        (vertical + horizontal).forEach {
            assertTrue("$format: $vertical $horizontal", it > expected * 0.85f && it < expected * 1.15f)
        }
    }

    @Test
    fun onePixelLinesSurviveInPng() = assertLinesSurvive(Bitmap.CompressFormat.PNG)

    @Test
    fun onePixelLinesSurviveInJpeg() = assertLinesSurvive(Bitmap.CompressFormat.JPEG)
}
