package com.yanlisdefteri.app.ui.navigation

import android.graphics.Bitmap
import android.graphics.Color
import androidx.exifinterface.media.ExifInterface
import com.yanlisdefteri.imaging.PhotoInput
import kotlinx.coroutines.runBlocking
import nu.pattern.OpenCV
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.io.IOException

private const val WIDTH = 800
private const val HEIGHT = 600

@RunWith(RobolectricTestRunner::class)
class StoredPhotoOpenerTest {
    @get:Rule
    val folder = TemporaryFolder()

    private var loads = 0
    private val opener =
        StoredPhotoOpener({
            loads++
            OpenCV.loadLocally()
        })

    /** Sol yarısı kırmızı, sağ yarısı mavi yatay fotoğraf. */
    private fun photo(orientation: Int): File {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val half = IntArray(WIDTH * HEIGHT) { if (it % WIDTH < WIDTH / 2) Color.RED else Color.BLUE }
        bitmap.setPixels(half, 0, WIDTH, 0, 0, WIDTH, HEIGHT)
        val file = folder.newFile("p$orientation.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 100, it) }
        ExifInterface(file).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
            setAttribute(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, "26")
            saveAttributes()
        }
        return file
    }

    private fun open(
        file: File,
        maxEdge: Int?,
    ): PhotoInput = runBlocking { opener.open(file.absolutePath, maxEdge) }

    private fun isRed(
        input: PhotoInput,
        x: Int,
        y: Int,
    ): Boolean {
        val (blue, _, red) = input.bgr.get(y, x)
        return red > 200 && blue < 60
    }

    @Test
    fun exif90IsAppliedAtFullAndReducedSize() {
        val file = photo(ExifInterface.ORIENTATION_ROTATE_90)

        listOf(null to 600, 200 to 150).forEach { (maxEdge, width) ->
            val input = open(file, maxEdge)

            assertEquals(width, input.bgr.cols())
            assertEquals(width * WIDTH / HEIGHT, input.bgr.rows())
            assertEquals(3, input.bgr.channels())
            assertTrue(isRed(input, width / 2, input.bgr.rows() / 4))
            assertTrue(!isRed(input, width / 2, input.bgr.rows() * 3 / 4))
            assertEquals(26.0, input.focal35mm)
            input.bgr.release()
        }
        assertEquals("Mat üretilmeden önce OpenCV yüklenir", 2, loads)
    }

    @Test
    fun allOrientationsMatchTheFullSizeReader() {
        (ExifInterface.ORIENTATION_NORMAL..ExifInterface.ORIENTATION_ROTATE_270).forEach { orientation ->
            val file = photo(orientation)
            val full = open(file, null)
            val small = open(file, 100)

            assertEquals("$orientation", 100, maxOf(small.bgr.cols(), small.bgr.rows()))
            listOf(1 to 1, 1 to 3, 3 to 1, 3 to 3).forEach { (x, y) ->
                assertEquals(
                    "$orientation ($x,$y)",
                    isRed(full, full.bgr.cols() * x / 4, full.bgr.rows() * y / 4),
                    isRed(small, small.bgr.cols() * x / 4, small.bgr.rows() * y / 4),
                )
            }
            full.bgr.release()
            small.bgr.release()
        }
    }

    @Test
    fun smallerPhotoIsNotEnlargedAndUnreadableFileThrows() {
        val input = open(photo(ExifInterface.ORIENTATION_NORMAL), 5000)

        assertEquals(WIDTH, input.bgr.cols())
        input.bgr.release()
        val bitmap = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
        val plain = folder.newFile("plain.png")
        plain.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertNull(open(plain, 100).focal35mm)
        val empty = folder.newFile("bos.jpg")
        assertThrows(IOException::class.java) { open(empty, 100) }
        assertThrows(IOException::class.java) { open(empty, null) }
    }
}
