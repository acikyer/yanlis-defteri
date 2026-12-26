package com.yanlisdefteri.app.e2e

import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.exifinterface.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.samples.SampleImages
import com.yanlisdefteri.app.testing.samples.SamplePage
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class SampleImagesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun write(
        page: SamplePage,
        name: String = page.name,
    ): File = SampleImages.write(page, folder.newFile("$name.jpg"))

    private fun size(file: File): Pair<Int, Int> {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, options)
        return options.outWidth to options.outHeight
    }

    @Test
    fun everyPageIsAPhoneSizedDistinctPhoto() {
        val files = SamplePage.entries.associateWith { write(it) }

        files.forEach { (page, file) ->
            val expected = if (page == SamplePage.SIDEWAYS_EXIF) 4000 to 3000 else 3000 to 4000
            assertEquals(page.name, expected, size(file))
        }
        val distinct = files.values.map { it.readBytes().contentHashCode() }.distinct()
        assertEquals(SamplePage.entries.size - 1, distinct.size)
    }

    private fun inkPixels(page: SamplePage): Int {
        val bitmap = SampleImages.bitmap(page)
        // Telefonda 12 milyon pikselin tek tek parlaklığı yarım dakika sürer; ızgara örneklemi oranı korur.
        val row = IntArray(bitmap.width)
        var ink = 0
        for (y in 0 until bitmap.height step SAMPLE_STEP) {
            bitmap.getPixels(row, 0, row.size, 0, y, row.size, 1)
            for (x in row.indices step SAMPLE_STEP) {
                if (luma(row[x]) < INK_LUMA) ink++
            }
        }
        bitmap.recycle()
        return ink
    }

    private fun luma(color: Int): Int =
        (Color.red(color) * RED_WEIGHT + Color.green(color) * GREEN_WEIGHT + Color.blue(color) * BLUE_WEIGHT) / WEIGHT_SUM

    @Test
    fun handCoversPartOfTheWriting() {
        val clean = inkPixels(SamplePage.CLEAN)
        val covered = inkPixels(SamplePage.HAND_COVERED)

        assertTrue("$covered / $clean", clean > 0 && covered < clean * MOST_INK)
    }

    @Test
    fun sidewaysPageCarriesItsOrientation() {
        val orientation = ExifInterface(write(SamplePage.SIDEWAYS_EXIF)).getAttributeInt(ExifInterface.TAG_ORIENTATION, 0)

        assertEquals(ExifInterface.ORIENTATION_ROTATE_90, orientation)
    }

    @Test
    fun drawingIsDeterministicAndDuplicateIsExact() {
        val clean = write(SamplePage.CLEAN).readBytes()

        assertArrayEquals(clean, write(SamplePage.CLEAN, "again").readBytes())
        assertArrayEquals(clean, write(SamplePage.DUPLICATE).readBytes())
    }

    private companion object {
        const val SAMPLE_STEP = 4
        const val INK_LUMA = 90
        const val RED_WEIGHT = 299
        const val GREEN_WEIGHT = 587
        const val BLUE_WEIGHT = 114
        const val WEIGHT_SUM = 1_000
        const val MOST_INK = 0.7f
    }
}
