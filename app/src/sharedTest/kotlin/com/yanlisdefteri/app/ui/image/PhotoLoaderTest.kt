package com.yanlisdefteri.app.ui.image

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PhotoLoaderTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun jpeg(
        width: Int,
        height: Int,
    ): File =
        File(context.cacheDir, "photo-$width-$height.jpg").also { file ->
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        }

    @Test
    fun decodesSmallerCopyThatStillCoversRequestedSide() {
        val bitmap = checkNotNull(decodePhoto(context, Uri.fromFile(jpeg(1600, 1200)), 400))

        assertEquals(400 to 300, bitmap.width to bitmap.height)
    }

    @Test
    fun appliesExifRotation() {
        val file = jpeg(800, 400)
        ExifInterface(file).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
            saveAttributes()
        }

        val bitmap = checkNotNull(decodePhoto(context, Uri.fromFile(file), 800))

        assertEquals(400 to 800, bitmap.width to bitmap.height)
    }

    @Test
    fun missingOrBrokenFileGivesNull() {
        val broken = File(context.cacheDir, "broken.jpg").apply { writeText("resim değil") }

        assertNull(decodePhoto(context, Uri.fromFile(broken), 100))
        assertNull(decodePhoto(context, Uri.fromFile(File(context.cacheDir, "yok.jpg")), 100))
    }

    @Test
    fun largePhotoIsDecodedBelowTwiceTheRequestedSide() {
        val bitmap = checkNotNull(decodePhoto(context, Uri.fromFile(jpeg(4000, 3000)), 240))

        assertEquals(250 to 187, bitmap.width to bitmap.height)
    }
}
