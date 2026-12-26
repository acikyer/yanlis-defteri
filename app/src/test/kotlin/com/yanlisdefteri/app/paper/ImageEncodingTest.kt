package com.yanlisdefteri.app.paper

import com.yanlisdefteri.app.paper.image.JpegCompressor
import com.yanlisdefteri.app.paper.image.Raster
import com.yanlisdefteri.app.paper.image.RowSource
import com.yanlisdefteri.app.paper.image.androidJpeg
import com.yanlisdefteri.app.paper.image.encodeForPrint
import com.yanlisdefteri.app.paper.image.loadForPrint
import com.yanlisdefteri.app.paper.image.shrinkByArea
import com.yanlisdefteri.app.paper.pdf.PdfImage
import com.yanlisdefteri.app.paper.pdf.PdfImageFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.zip.InflaterInputStream
import kotlin.math.abs
import kotlin.random.Random

private const val WHITE = 0xFFFFFF
private const val SIDE = 120

@RunWith(RobolectricTestRunner::class)
class ImageEncodingTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun raster(color: (Int, Int) -> Int) = Raster(SIDE, SIDE, IntArray(SIDE * SIDE) { color(it % SIDE, it / SIDE) })

    private fun gray(level: Int) = level * 0x010101

    private val noJpeg = JpegCompressor { ByteArray(it.width * it.height * 3) }

    /** PNG süzgeçlerini geri alıp 8 bit karşılığı örnekleri döner. */
    private fun samples(
        image: PdfImage,
        colors: Int = 1,
    ): List<Int> {
        val data = InflaterInputStream(image.data.inputStream()).readBytes()
        val bits = image.bitsPerComponent
        val rowBytes = (image.width * colors * bits + 7) / 8
        val bpp = maxOf(1, colors * bits / 8)
        var previous = IntArray(rowBytes)
        return (0 until image.height).flatMap { y ->
            val filter = data[y * (rowBytes + 1)].toInt()
            val row = IntArray(rowBytes)
            for (x in 0 until rowBytes) {
                val left = if (x >= bpp) row[x - bpp] else 0
                val up = previous[x]
                val corner = if (x >= bpp) previous[x - bpp] else 0
                val base = left + up - corner
                val paeth = listOf(left, up, corner).minBy { abs(base - it) }
                val prediction = listOf(0, left, up, (left + up) / 2, paeth)[filter]
                row[x] = ((data[y * (rowBytes + 1) + 1 + x].toInt() and 0xFF) + prediction) and 0xFF
            }
            previous = row
            if (bits == 8) row.toList() else row.flatMap { listOf(it shr 4, it and 15) }.take(image.width)
        }
    }

    @Test
    fun textBecomesFourBitGrayAndKeepsThinStrokesAndDots() {
        val random = Random(1)
        val input =
            raster { x, y ->
                when {
                    x == 30 || (x == 60 && y == 60) -> gray(30)
                    x == 90 -> gray(200)
                    else -> gray(244 + random.nextInt(12))
                }
            }

        val image = encodeForPrint(input, noJpeg)
        val values = samples(image)

        assertEquals("/DeviceGray", image.colorSpace)
        assertEquals(4, image.bitsPerComponent)
        assertEquals(2, values[10 * SIDE + 30])
        assertEquals(2, values[60 * SIDE + 60])
        assertEquals(12, values[10 * SIDE + 90])
        assertTrue(values.filterIndexed { index, _ -> index % SIDE !in listOf(30, 60, 90) }.all { it == 15 })
    }

    @Test
    fun tonedGrayKeepsEightBits() {
        val input = raster { x, _ -> gray(x * 2) }

        val image = encodeForPrint(input, noJpeg)

        assertEquals("/DeviceGray", image.colorSpace)
        assertEquals(8, image.bitsPerComponent)
        assertEquals(List(SIDE) { it * 2 }, samples(image).take(SIDE))
    }

    @Test
    fun smallRedMarkKeepsColourThroughAPalette() {
        val input = raster { x, y -> if (x in 10..14 && y in 10..14) 0xD01020 else WHITE }

        val image = encodeForPrint(input, noJpeg)

        assertTrue(image.colorSpace.startsWith("[/Indexed /DeviceRGB 1 <"))
        assertTrue("D01020" in image.colorSpace)
        assertEquals(PdfImageFilter.FLATE, image.filter)
        val values = samples(image)
        assertTrue(values[0] != values[12 * SIDE + 12])
    }

    @Test
    fun manyColoursCompareLosslessWithJpeg() {
        val random = Random(2)
        val photo = raster { _, _ -> random.nextInt(WHITE) }
        val smooth = raster { x, y -> (x * 2 shl 16) or (y * 2 shl 8) or 90 }

        val noisy = encodeForPrint(photo, androidJpeg)
        val lossless = encodeForPrint(smooth, noJpeg)

        assertEquals(PdfImageFilter.JPEG, noisy.filter)
        assertEquals("/DeviceRGB", noisy.colorSpace)
        assertEquals(PdfImageFilter.FLATE, lossless.filter)
        assertEquals("/DeviceRGB", lossless.colorSpace)
        assertEquals(listOf(0, 0, 90, 2, 0, 90), samples(lossless, colors = 3).take(6))
    }

    @Test
    fun areaShrinkKeepsAOnePixelLineVisible() {
        val source = RowSource { _, target -> for (x in target.indices) target[x] = if (x == 7) 0 else WHITE }

        val result = shrinkByArea(source, 30, 30, 10, 10)

        assertEquals(gray(170), result.pixels[2])
        assertEquals(WHITE, result.pixels[1])
    }

    @Test
    fun downsamplesOnlyAboveFourHundredDpi() {
        val file = PaperFixtures.questionImage(folder.newFile(), seed = 1, colored = false, width = 2000, height = 1000)

        val large = loadForPrint(file, printedWidthMm = 50.8f, questionId = 1)
        val small = loadForPrint(file, printedWidthMm = 180f, questionId = 1)

        assertEquals(800 to 400, large.width to large.height)
        assertEquals(2000 to 1000, small.width to small.height)
    }
}
