package com.yanlisdefteri.app.ui.navigation

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.navigation.toRoute
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.ui.camera.chromeColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

private const val HOME = "HomeRoute"
private const val QUEUE = "QueueRoute"
private const val RESULTS = "ResultsRoute"

/** Kamera geçişleri. */
@RunWith(AndroidJUnit4::class)
class CaptureGraphTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val graph by lazy { CaptureGraphHarness(compose) }

    private fun shutter() = compose.onNodeWithContentDescription("Fotoğraf çek")

    private fun close() = compose.onNodeWithContentDescription("Kapat")

    private fun done() = compose.onNodeWithText("Bitti")

    @Test
    fun finishedCameraOpensTheQueueAndLeavesTheStack() {
        graph.show()
        graph.go(CameraRoute())
        assertNull(graph.navController.currentBackStackEntry?.toRoute<CameraRoute>()?.retakePhotoId)

        shutter().performClick()
        done().performClick()
        compose.waitForIdle()

        assertEquals(listOf(HOME, QUEUE), graph.stack())
    }

    @Test
    fun closeAndEmptyDoneReturnToThePreviousScreenOnce() {
        graph.show()
        graph.go(CameraRoute())
        graph.doubleTap(close())
        assertEquals(listOf(HOME), graph.stack())

        graph.go(CameraRoute())
        done().performClick()
        compose.waitForIdle()
        assertEquals(listOf(HOME), graph.stack())

        graph.go(CameraRoute())
        graph.systemBack()
        assertEquals(listOf(HOME), graph.stack())
    }

    @Test
    fun retakeCarriesThePhotoIdAndReturnsToResults() {
        graph.show()
        graph.go(ResultsRoute)
        graph.go(CameraRoute(retakePhotoId = "7"))
        assertEquals("7", graph.navController.currentBackStackEntry?.toRoute<CameraRoute>()?.retakePhotoId)
        compose.onNodeWithText("Yeniden çek").assertIsDisplayed()

        shutter().performClick()
        compose.waitForIdle()

        assertEquals(listOf(HOME, RESULTS), graph.stack())
        assertEquals("7", graph.intake.calls.single().replacesPhotoId)
    }

    @Test
    fun singleShotHandsThePathToThePreviousScreen() {
        graph.show()
        graph.go(ResultsRoute)
        graph.go(CameraRoute(singleShot = true))

        shutter().performClick()
        compose.waitForIdle()

        assertEquals(listOf(HOME, RESULTS), graph.stack())
        val path = graph.navController.currentBackStackEntry?.savedStateHandle?.get<String>(CAPTURED_PHOTO_PATH)
        assertNotNull(path)
        assertEquals("foto-1", File(requireNotNull(path)).readText())
    }

    @Test
    fun cameraNavyFillsThePaddingLeftByTheRoot() {
        graph.show(padded = true)
        graph.go(CameraRoute())

        val image: Bitmap = compose.onRoot().captureToImage().asAndroidBitmap()

        val expected = chromeColor.toArgb()
        assertEquals(expected, image.getPixel(2, image.height - 2))
        assertEquals(expected, image.getPixel(image.width - 3, image.height - 2))
        assertEquals(expected, image.getPixel(2, image.height / 2))
    }
}
