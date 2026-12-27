package com.yanlisdefteri.app.ui.tagging

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.ui.components.AppButton
import com.yanlisdefteri.app.ui.components.LocalImageContext
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SolutionCaptureTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun captureSolutionViewer() {
        val photo = samplePhoto("viewer")

        val files =
            compose.captureScreen("tagging-viewer") {
                CompositionLocalProvider(LocalImageContext provides Dispatchers.Unconfined) {
                    SolutionViewer(photo, {}, {}, {})
                }
            }

        assertTrue(files.all { it.length() > 0 })
    }

    @Test
    fun captureSourceDialog() {
        val files =
            compose.captureScreen("tagging-source-dialog") {
                TaggingDialog("Çözüm fotoğrafı", {}) { AppButton("Fotoğraf çek", {}, Modifier.fillMaxWidth()) }
            }

        assertTrue(files.all { it.length() > 0 })
    }
}
