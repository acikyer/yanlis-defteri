package com.yanlisdefteri.app.ui.tagging

import android.graphics.Bitmap
import android.graphics.BitmapFactory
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

            gateway.attachSolution(id, SolutionSource.CameraFile(capture.path))

            assertEquals(1500 to 3000, size(checkNotNull(solution(id))))
            assertFalse(capture.exists())
        }

    @Test
    fun replacingAndRemovingLeaveNoOldFiles() =
        runBlocking {
            val id = notebook.addQuestion()
            gateway.attachSolution(id, SolutionSource.Gallery(Uri.fromFile(photo("bir", 600, 400))))
            val first = checkNotNull(solution(id))

            gateway.attachSolution(id, SolutionSource.Gallery(Uri.fromFile(photo("iki", 500, 300))))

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
                runBlocking { gateway.attachSolution(id, SolutionSource.CameraFile(broken.path)) }
            }

            assertTrue(broken.exists())
            assertTrue(storedSolutions().isEmpty())
        }

    @Test
    fun unreadableGalleryUriThrowsFileNotFound() {
        val missing = Uri.fromFile(File(notebook.context.cacheDir, "yok.jpg"))

        assertThrows(FileNotFoundException::class.java) {
            runBlocking { gateway.attachSolution(notebook.addQuestion(), SolutionSource.Gallery(missing)) }
        }
    }

    @Test
    fun photoForADeletedQuestionLeavesNoFile() =
        runBlocking {
            val capture = photo("sahipsiz", 300, 200)

            gateway.attachSolution("yok", SolutionSource.CameraFile(capture.path))

            assertTrue(storedSolutions().isEmpty())
            assertTrue(capture.exists())
        }
}
