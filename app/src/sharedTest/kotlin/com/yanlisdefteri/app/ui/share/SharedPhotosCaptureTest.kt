package com.yanlisdefteri.app.ui.share

import android.net.Uri
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.testing.drawnPhoto
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SharedPhotosCaptureTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun capturesThreePhotos() {
        val uris = (1..3).map { Uri.fromFile(drawnPhoto(it)) }

        val files =
            compose.captureScreen("share-three") {
                SharedPhotosContent(SharedPhotosUiState(uris, "WhatsApp"), {}, {}, {})
            }

        assertTrue(files.all { it.length() > 0 })
    }

    @Test
    fun capturesError() {
        val uris = listOf(Uri.fromFile(drawnPhoto(1)))

        val files =
            compose.captureScreen("share-error") {
                SharedPhotosContent(SharedPhotosUiState(uris, error = ImportError.ALL_UNREADABLE), {}, {}, {})
            }

        assertTrue(files.all { it.length() > 0 })
    }
}
