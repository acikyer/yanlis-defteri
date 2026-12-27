package com.yanlisdefteri.app.ui.navigation

import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.net.toUri
import androidx.navigation.toRoute
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.capture.QueueStatus
import com.yanlisdefteri.app.pdf.PdfOpenException
import com.yanlisdefteri.app.pdf.PdfProblem
import com.yanlisdefteri.app.testing.queueItem
import com.yanlisdefteri.app.testing.sharedUris
import com.yanlisdefteri.data.db.PhotoSource
import com.yanlisdefteri.app.testing.Covers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val HOME = "HomeRoute"
private const val QUEUE = "QueueRoute"
private const val GALLERY = "GalleryRoute"
private const val SHARED = "SharedPhotosRoute"
private const val PDF = "PdfPagesRoute"
private const val OFFLINE = "OfflineQueueRoute"

/** Paylaşım, PDF ve sıra geçişleri. */
@RunWith(AndroidJUnit4::class)
class CaptureGraphShareTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val graph by lazy { CaptureGraphHarness(compose) }

    private fun back() = compose.onNodeWithContentDescription("Geri")

    private fun sharePhotos() = graph.share("image/jpeg", sharedUris(3))

    @Test
    @Covers("PAY-01")
    fun sharedPhotosOpenOverAnyScreenAndBackGoesHome() {
        graph.show()
        graph.go(GalleryRoute)

        sharePhotos()
        sharePhotos()
        assertEquals(listOf(HOME, GALLERY, SHARED), graph.stack())
        compose.onNodeWithText("3 fotoğraf geldi").assertExists()
        assertNull(graph.inbox.content.value)

        graph.doubleTap(back())
        assertEquals(listOf(HOME), graph.stack())

        graph.go(QueueRoute)
        sharePhotos()
        graph.systemBack()
        assertEquals(listOf(HOME), graph.stack())
        assertTrue(graph.intake.calls.isEmpty())
    }

    @Test
    @Covers("PAY-04")
    fun shareThatStartsTheAppKeepsHomeUnderneathAndImportOpensTheQueue() {
        graph.inbox.accept(
            android.content.Intent(android.content.Intent.ACTION_SEND)
                .setType("image/jpeg")
                .putExtra(android.content.Intent.EXTRA_STREAM, sharedUris(1).single()),
            null,
        )
        graph.show()
        assertEquals(listOf(HOME, SHARED), graph.stack())

        compose.onNodeWithText("1 fotoğrafı işle").performClick()
        compose.waitForIdle()

        assertEquals(listOf(HOME, QUEUE), graph.stack())
        assertEquals(listOf(sharedUris(1)), graph.intake.calls.map { it.images })
        assertEquals(PhotoSource.SHARE, graph.intake.calls.single().source)
    }

    @Test
    fun sharedPdfOpensItsPagesAndANewOneReplacesIt() {
        graph.show()

        graph.share("application/pdf", listOf("content://baska.uygulama/bir.pdf".toUri()))
        graph.share("application/pdf", listOf("content://baska.uygulama/iki.pdf".toUri()))

        assertEquals(listOf(HOME, PDF), graph.stack())
        assertEquals("content://baska.uygulama/iki.pdf", graph.navController.currentBackStackEntry?.toRoute<PdfPagesRoute>()?.uri)
        assertNull(graph.inbox.content.value)
        graph.doubleTap(back())
        assertEquals(listOf(HOME), graph.stack())
    }

    @Test
    @Covers("PDF-04")
    fun anotherPdfReplacesTheBrokenOne() {
        graph.pdfReader.failure = PdfOpenException(PdfProblem.CORRUPT)
        graph.show()
        graph.go(PdfPagesRoute("content://test/eski.pdf"))
        graph.pdfReader.failure = null

        compose.onNodeWithText("Başka PDF seç").performClick()
        compose.waitForIdle()

        assertTrue(graph.system.launches.single().contract is ActivityResultContracts.OpenDocument)
        assertEquals(listOf(HOME, PDF), graph.stack())
        assertEquals("content://test/yeni.pdf", graph.navController.currentBackStackEntry?.toRoute<PdfPagesRoute>()?.uri)
        compose.onNodeWithContentDescription("Sayfa 1").assertExists()
    }

    @Test
    @Covers("ISL-06", "CEV-03")
    fun queueOpensOfflineListAndItsButtonsWork() {
        graph.connectivity.online.value = false
        graph.setQueue(queueItem("1", QueueStatus.LABEL_PENDING, questionId = "9"))
        graph.show()
        graph.go(QueueRoute)

        compose.onNodeWithText("Sonuçları gör").performClick()
        assertEquals(1, graph.resultsOpened)

        graph.doubleTap(compose.onNodeWithText("İnternet yok, 1 soru etiket bekliyor"))
        assertEquals(listOf(HOME, QUEUE, OFFLINE), graph.stack())
        compose.onNodeWithText("Elle etiketle").performClick()
        assertEquals(listOf("9"), graph.labelled)

        graph.doubleTap(compose.onNodeWithText("Soru çek"))
        assertEquals(listOf(HOME, QUEUE, OFFLINE, "CameraRoute"), graph.stack())
        compose.onNodeWithContentDescription("Fotoğraf çek").performClick()
        compose.onNodeWithText("Bitti").performClick()
        compose.waitForIdle()
        assertEquals(listOf(HOME, QUEUE), graph.stack())

        graph.doubleTap(back())
        assertEquals(listOf(HOME), graph.stack())
    }

    @Test
    @Covers("CEV-01")
    fun offlineBackReturnsHome() {
        graph.show()
        graph.go(QueueRoute)
        graph.go(OfflineQueueRoute)

        graph.doubleTap(back())
        assertEquals(listOf(HOME), graph.stack())

        graph.go(QueueRoute)
        graph.go(OfflineQueueRoute)
        graph.systemBack()
        assertEquals(listOf(HOME), graph.stack())
    }

    @Test
    fun queueBackReturnsHomeEvenOverTheGallery() {
        graph.show()
        graph.go(GalleryRoute)
        graph.go(QueueRoute)
        graph.doubleTap(back())
        assertEquals(listOf(HOME), graph.stack())

        graph.go(GalleryRoute)
        graph.go(QueueRoute)
        graph.systemBack()
        assertEquals(listOf(HOME), graph.stack())
    }

    @Test
    fun newPhotosReplaceAShareScreenBuriedUnderAPdf() {
        graph.show()
        sharePhotos()
        graph.share("application/pdf", listOf("content://baska.uygulama/bir.pdf".toUri()))
        assertEquals(listOf(HOME, SHARED, PDF), graph.stack())

        graph.share("image/jpeg", sharedUris(2))

        assertEquals(listOf(HOME, SHARED), graph.stack())
        compose.onNodeWithText("2 fotoğraf geldi").assertExists()
        assertNull(graph.inbox.content.value)
    }
}
