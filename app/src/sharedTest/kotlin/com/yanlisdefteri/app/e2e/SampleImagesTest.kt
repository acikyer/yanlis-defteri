package com.yanlisdefteri.app.e2e

import android.graphics.BitmapFactory
import androidx.exifinterface.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.samples.SampleImages
import com.yanlisdefteri.app.testing.samples.SamplePage
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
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
}
