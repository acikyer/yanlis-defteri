package com.yanlisdefteri.app.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.testing.QueueDispatcher
import com.yanlisdefteri.app.ui.results.sampleImage
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class LocalImageTest {
    @get:Rule
    val compose = createComposeRule()

    private val cache get() = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir

    @Test
    fun decodeShrinksToTargetWithoutGoingBelowIt() {
        val path = sampleImage("buyuk", listOf("Soru"))

        val bitmap = checkNotNull(decodeSampledBitmap(path, 100, 100))

        assertEquals(120, bitmap.width)
        assertEquals(138, bitmap.height)
    }

    @Test
    fun zoomableDecodeKeepsAtLeast2048OnTheLongEdge() {
        val large = blank("genis", 3000, 2250)
        val huge = blank("dev", 4032, 3024)
        val small = blank("kucuk", 800, 600)

        assertEquals(3000 to 2250, checkNotNull(decodeZoomableBitmap(large)).let { it.width to it.height })
        assertEquals(2048 to 1536, checkNotNull(decodeZoomableBitmap(huge)).let { it.width to it.height })
        assertEquals(800 to 600, checkNotNull(decodeZoomableBitmap(small)).let { it.width to it.height })
        assertEquals(1500, checkNotNull(decodeSampledBitmap(large, 2048, 2048)).width)
    }

    private fun blank(
        name: String,
        width: Int,
        height: Int,
    ): String {
        val file = File(cache, "$name.jpg")
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return file.absolutePath
    }

    @Test
    fun missingAndBrokenFilesDecodeToNothing() {
        val broken = File(cache, "bozuk.png").apply { writeText("görsel değil") }

        assertNull(decodeSampledBitmap(File(cache, "yok.png").absolutePath, 100, 100))
        assertNull(decodeSampledBitmap(broken.absolutePath, 100, 100))
    }

    @Test
    fun oldImageIsNotShownWhileTheNewPathDecodes() {
        val dispatcher = QueueDispatcher()
        var path by mutableStateOf(sampleImage("ilk", listOf("Bir")))
        val next = sampleImage("sonraki", listOf("İki"))
        showQueued(dispatcher) { path }
        decode(dispatcher)
        compose.onNodeWithTag(LOCAL_IMAGE_LOADED_TAG).assertExists()

        path = next

        compose.onNodeWithTag(LOCAL_IMAGE_LOADED_TAG).assertDoesNotExist()
        decode(dispatcher)
        compose.onNodeWithTag(LOCAL_IMAGE_LOADED_TAG).assertExists()
    }

    @Test
    fun rewrittenFileIsReadAgainWhenTheScreenResumes() {
        val dispatcher = QueueDispatcher()
        val owner = TestOwner()
        val path = sampleImage("degisen", listOf("Bir"))
        compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.RESUMED }
        showQueued(dispatcher, owner) { path }
        decode(dispatcher)

        resumeAgain(owner)
        assertEquals(0, dispatcher.pending)

        File(path).appendText("ek")
        resumeAgain(owner)
        assertEquals(1, dispatcher.pending)
    }

    private fun showQueued(
        dispatcher: QueueDispatcher,
        owner: LifecycleOwner = TestOwner(),
        path: () -> String,
    ) {
        compose.setContent {
            YanlisDefteriTheme {
                CompositionLocalProvider(LocalImageContext provides dispatcher, LocalLifecycleOwner provides owner) {
                    LocalImage(path(), Modifier.size(80.dp))
                }
            }
        }
    }

    private fun decode(dispatcher: QueueDispatcher) {
        compose.waitForIdle()
        compose.runOnUiThread { dispatcher.runAll() }
        compose.waitForIdle()
    }

    private fun resumeAgain(owner: TestOwner) {
        compose.runOnUiThread {
            owner.registry.currentState = Lifecycle.State.STARTED
            owner.registry.currentState = Lifecycle.State.RESUMED
        }
        compose.waitForIdle()
    }

    private class TestOwner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this)
        override val lifecycle: Lifecycle get() = registry
    }

    @Test
    fun showsImageThenPlaceholderWhenPathChanges() {
        var path by mutableStateOf(sampleImage("gorsel", listOf("Soru")))
        compose.setContent {
            YanlisDefteriTheme {
                CompositionLocalProvider(LocalImageContext provides Dispatchers.Unconfined) {
                    LocalImage(path, Modifier.size(80.dp))
                }
            }
        }
        compose.onNodeWithTag(LOCAL_IMAGE_LOADED_TAG).assertExists()

        path = "/yok/silinmis.png"

        compose.onNodeWithTag(LOCAL_IMAGE_MISSING_TAG).assertExists()
        compose.onNodeWithTag(LOCAL_IMAGE_LOADED_TAG).assertDoesNotExist()
    }
}
