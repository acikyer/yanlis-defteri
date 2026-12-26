package com.yanlisdefteri.app.ui.tagging

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.io.FileNotFoundException

@RunWith(RobolectricTestRunner::class)
class DataSolutionTest {
    private val notebook = TaggingNotebook()
    private val gateway = notebook.gateway

    private fun photo(
        name: String,
        width: Int,
        height: Int,
        orientation: Int = ExifInterface.ORIENTATION_NORMAL,
    ): File {
        val file = File(notebook.context.cacheDir, "$name.jpg")
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        ExifInterface(file).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
            saveAttributes()
        }
        return file
    }

    private suspend fun solution(id: String): String? = gateway.observe(id).first()?.solutionPath

    private fun size(path: String): Pair<Int, Int> {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, options)
        return options.outWidth to options.outHeight
    }

    private fun storedSolutions(): List<String> =
        notebook.data.files
            .file("solutions/x")
            .parentFile
            ?.list()
            .orEmpty()
            .toList()

    @Test
    fun cameraPhotoIsShrunkTurnedUprightAndItsCacheFileDeleted() =
        runBlocking {
            val id = notebook.addQuestion()
            val capture = photo("cekim", 4000, 2000, ExifInterface.ORIENTATION_ROTATE_90)

            gateway.attachSolution(id, SolutionSource.CameraFile(capture.path), null)

            assertEquals(1500 to 3000, size(checkNotNull(solution(id))))
            assertFalse(capture.exists())
        }

    @Test
    fun replacingAndRemovingLeaveNoOldFiles() =
        runBlocking {
            val id = notebook.addQuestion()
            gateway.attachSolution(id, SolutionSource.Gallery(Uri.fromFile(photo("bir", 600, 400))), null)
            val first = checkNotNull(solution(id))

            gateway.attachSolution(id, SolutionSource.Gallery(Uri.fromFile(photo("iki", 500, 300))), null)

            assertFalse(File(first).exists())
            assertEquals(500 to 300, size(checkNotNull(solution(id))))
            gateway.removeSolution(id)
            assertNull(solution(id))
            assertTrue(storedSolutions().isEmpty())
        }

    @Test
    fun brokenPhotoIsNamedAndKept() =
        runBlocking {
            val id = notebook.addQuestion()
            val broken = File(notebook.context.cacheDir, "bozuk.jpg").apply { writeText("görsel değil") }

            assertThrows(BrokenImageException::class.java) {
                runBlocking { gateway.attachSolution(id, SolutionSource.CameraFile(broken.path), null) }
            }

            assertTrue(broken.exists())
            assertTrue(storedSolutions().isEmpty())
        }

    @Test
    fun unreadableGalleryUriThrowsFileNotFound() {
        val missing = Uri.fromFile(File(notebook.context.cacheDir, "yok.jpg"))

        assertThrows(FileNotFoundException::class.java) {
            runBlocking { gateway.attachSolution(notebook.addQuestion(), SolutionSource.Gallery(missing), null) }
        }
    }

    @Test
    fun photoForADeletedQuestionLeavesNoFile() =
        runBlocking {
            val capture = photo("sahipsiz", 300, 200)

            gateway.attachSolution("yok", SolutionSource.CameraFile(capture.path), null)

            assertTrue(storedSolutions().isEmpty())
            assertTrue(capture.exists())
        }

    @Test
    fun missingCameraFileIsIgnoredOnlyWhenTheQuestionAlreadyHasASolution() =
        runBlocking {
            val id = notebook.addQuestion()
            val capture = photo("tek", 300, 200)
            val source = SolutionSource.CameraFile(capture.path)
            gateway.attachSolution(id, source, null)
            val first = solution(id)

            gateway.attachSolution(id, source, null)

            assertEquals(first, solution(id))
            gateway.removeSolution(id)
            assertThrows(MissingPhotoException::class.java) { runBlocking { gateway.attachSolution(id, source, null) } }
            Unit
        }

    @Test
    fun missingCameraFileForAReplacementIsDoneOnlyIfTheSolutionChanged() =
        runBlocking {
            val id = notebook.addQuestion()
            gateway.attachSolution(id, SolutionSource.Gallery(Uri.fromFile(photo("eski", 600, 400))), null)
            val old = checkNotNull(solution(id))
            val capture = photo("yeni", 300, 200)
            val source = SolutionSource.CameraFile(capture.path)
            capture.delete()

            assertThrows(MissingPhotoException::class.java) { runBlocking { gateway.attachSolution(id, source, old) } }
            assertEquals(old, solution(id))

            gateway.attachSolution(id, SolutionSource.Gallery(Uri.fromFile(photo("eklenen", 500, 300))), old)
            val added = solution(id)
            gateway.attachSolution(id, source, old)

            assertEquals(added, solution(id))
        }

    @Test
    fun exifTurnsAndMirrorsAreAppliedToTheStoredSolution() {
        // Sol üst, sağ üst, sol alt, sağ alt köşelerde beklenen renkler.
        val expected =
            mapOf(
                ExifInterface.ORIENTATION_ROTATE_90 to "BRYG",
                ExifInterface.ORIENTATION_ROTATE_270 to "GYRB",
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL to "GRYB",
                ExifInterface.ORIENTATION_TRANSPOSE to "RBGY",
                ExifInterface.ORIENTATION_TRANSVERSE to "YGBR",
            )

        expected.forEach { (orientation, corners) ->
            val source = SolutionSource.CameraFile(quadrants(orientation).path)

            val bitmap = readSolutionImage(source, notebook.context.contentResolver)

            assertEquals("yön $orientation", corners, corners(bitmap))
        }
    }

    private fun quadrants(orientation: Int): File {
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        listOf(Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW).forEachIndexed { index, color ->
            val left = (index % 2) * 32f
            val top = (index / 2) * 32f
            canvas.drawRect(left, top, left + 32f, top + 32f, Paint().apply { this.color = color })
        }
        val file = File(notebook.context.cacheDir, "yon$orientation.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 100, it) }
        ExifInterface(file).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
            saveAttributes()
        }
        return file
    }

    private fun corners(bitmap: Bitmap): String =
        listOf(16 to 16, 48 to 16, 16 to 48, 48 to 48).joinToString("") { (x, y) ->
            val pixel = bitmap.getPixel(x, y)
            val red = Color.red(pixel) > 128
            val green = Color.green(pixel) > 128
            when {
                red && green -> "Y"
                red -> "R"
                green -> "G"
                else -> "B"
            }
        }
}
