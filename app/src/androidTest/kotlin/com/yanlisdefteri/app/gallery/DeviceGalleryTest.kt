package com.yanlisdefteri.app.gallery

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.yanlisdefteri.app.testing.drawPaper
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

// Uygulama kendi eklediği görseli izinsiz okuyabilir; bu davranış Android 10 ile başladı.
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = Build.VERSION_CODES.Q)
class DeviceGalleryTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val gallery = MediaStoreGallery(context)
    private val added = mutableListOf<Uri>()

    @After
    fun remove() {
        added.forEach { context.contentResolver.delete(it, null, null) }
    }

    private fun addPhoto(): Uri {
        val values =
            ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "yanlis-test-${System.nanoTime()}.jpg")
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            }
        val uri = checkNotNull(context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
        added += uri
        checkNotNull(context.contentResolver.openOutputStream(uri)).use {
            drawPaper(600, 800, 1).compress(Bitmap.CompressFormat.JPEG, 90, it)
        }
        return uri
    }

    @Test
    fun newPhotoComesFirstWithThumbnail() =
        runBlocking {
            val uri = addPhoto()

            val first = gallery.photoIds().first()

            assertEquals(ContentUris.parseId(uri), first)
            assertNotNull(gallery.thumbnail(gallery.uriFor(first), 256))
        }
}
