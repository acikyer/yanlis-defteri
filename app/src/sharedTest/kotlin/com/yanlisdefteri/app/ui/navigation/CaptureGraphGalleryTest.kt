package com.yanlisdefteri.app.ui.navigation

import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.toRoute
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val HOME = "HomeRoute"
private const val CAMERA = "CameraRoute"
private const val GALLERY = "GalleryRoute"
private const val QUEUE = "QueueRoute"
private const val IO_WAIT_MS = 5_000L

/** Galeri ve PDF seçimi geçişleri. */
@RunWith(AndroidJUnit4::class)
class CaptureGraphGalleryTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val graph by lazy { CaptureGraphHarness(compose) }

    private fun close() = compose.onNodeWithContentDescription("Kapat")

    private fun back() = compose.onNodeWithContentDescription("Geri")

    private fun importFromSystem() {
        compose.onNodeWithText("Sistem galerisinden seç").performClick()
        compose.onNodeWithText("2 fotoğrafı işle").performClick()
        compose.waitForIdle()
    }

    @Test
    @Covers("EKL-01")
    fun galleryBackReturnsToTheScreenItCameFrom() {
        graph.show()
        graph.go(QueueRoute)
        compose.onNodeWithText("Sıraya fotoğraf ekle").performClick()
        compose.waitForIdle()
        assertEquals(listOf(HOME, QUEUE, GALLERY), graph.stack())

        back().performClick()
        compose.waitForIdle()

        assertEquals(listOf(HOME, QUEUE), graph.stack())
        compose.onNodeWithText("Sıraya fotoğraf ekle").assertExists()
    }

    @Test
    @Covers("EKL-03")
    fun galleryButtonsOpenTheirScreensOnce() {
        graph.show()
        graph.go(GalleryRoute)

        graph.doubleTap(compose.onNodeWithContentDescription("Kamerayı aç"))
        assertEquals(listOf(HOME, GALLERY, CAMERA), graph.stack())
        close().performClick()
        compose.waitForIdle()

        graph.doubleTap(back())
        assertEquals(listOf(HOME), graph.stack())
    }

    @Test
    fun galleryImportReplacesTheGalleryWithTheQueue() {
        graph.show()
        graph.go(GalleryRoute)

        importFromSystem()

        assertEquals(listOf(HOME, QUEUE), graph.stack())
    }

    @Test
    fun galleryImportReturnsToAnExistingQueue() {
        graph.show()
        graph.go(QueueRoute)
        graph.doubleTap(compose.onNodeWithText("Sıraya fotoğraf ekle"))
        assertEquals(listOf(HOME, QUEUE, GALLERY), graph.stack())

        importFromSystem()

        assertEquals(listOf(HOME, QUEUE), graph.stack())
    }

    @Test
    @Covers("EKL-02")
    fun pickedPdfOpensItsPagesAndImportLeavesBothScreens() {
        graph.show()
        graph.go(GalleryRoute)
        compose.onNodeWithText("PDF’ten al").performClick()
        compose.waitForIdle()
        val launch = graph.system.launches.single()
        assertTrue(launch.contract is ActivityResultContracts.OpenDocument)
        assertArrayEquals(arrayOf("application/pdf"), launch.input as Array<*>)
        assertEquals(listOf(HOME, GALLERY, "PdfPagesRoute"), graph.stack())
        compose.onNodeWithContentDescription("Sayfa 12").assertDoesNotExist()
        compose.onNodeWithText("deneme-3.pdf, 12 sayfa").assertExists()
        assertEquals("content://test/yeni.pdf", graph.navController.currentBackStackEntry?.toRoute<PdfPagesRoute>()?.uri)

        compose.onNodeWithContentDescription("Sayfa 1").performClick()
        compose.onNodeWithText("1 sayfadaki soruları ayır").performClick()
        compose.waitUntil(IO_WAIT_MS) { graph.stack().last() == QUEUE }

        assertEquals(listOf(HOME, QUEUE), graph.stack())
    }
}
