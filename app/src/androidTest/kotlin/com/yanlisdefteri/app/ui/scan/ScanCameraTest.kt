package com.yanlisdefteri.app.ui.scan

import android.Manifest
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.camera.view.PreviewView
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.scan.ScanViewModel
import com.yanlisdefteri.app.scan.ScannedQuestion
import com.yanlisdefteri.app.scan.ScannedQuestions
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private object EmptyNotebook : ScannedQuestions {
    override suspend fun find(id: String): ScannedQuestion? = null

    override suspend fun record(
        id: String,
        solved: Boolean,
    ) = true
}

/** Sanal cihazın gerçek CameraX önizlemesi açılır. */
@RunWith(AndroidJUnit4::class)
class ScanCameraTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun realCameraPreviewStartsStreaming() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.uiAutomation.grantRuntimePermission(instrumentation.targetContext.packageName, Manifest.permission.CAMERA)
        val model = ScanViewModel(EmptyNotebook)
        compose.setContent {
            YanlisDefteriTheme { ScanRoute(model, onClose = {}, onOpenQuestion = {}) }
        }

        compose.waitUntil(20_000) {
            compose.runOnUiThread {
                findPreview(compose.activity.window.decorView)?.previewStreamState?.value == PreviewView.StreamState.STREAMING
            }
        }
        compose.onNodeWithText("Karekodu kameraya gösterin").assertExists()
    }

    private fun findPreview(view: View): PreviewView? =
        when (view) {
            is PreviewView -> view
            is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { findPreview(view.getChildAt(it)) }
            else -> null
        }
}
