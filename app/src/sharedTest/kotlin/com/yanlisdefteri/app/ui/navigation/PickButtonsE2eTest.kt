package com.yanlisdefteri.app.ui.navigation

import android.Manifest
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.fakeUri
import com.yanlisdefteri.app.ui.gallery.galleryPermissions
import com.yanlisdefteri.data.db.PhotoSource
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

private const val HOME = "HomeRoute"
private const val QUEUE = "QueueRoute"
private const val GALLERY = "GalleryRoute"
private const val PDF = "PdfPagesRoute"
private const val IO_WAIT_MS = 5_000L

/** Fotoğraf seçme ve PDF ekranı düğmeleri, gerçek gezinme grafiğinde. */
@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions") // Her liste kodu ve ekran durumu ayrı test ister.
class PickButtonsE2eTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val graph by lazy { CaptureGraphHarness(compose) }

    private fun openGallery(
        photos: Int,
        granted: Boolean = true,
    ) {
        graph.gallery.ids = (1L..photos).toList()
        if (granted) graph.system.granted += galleryPermissions().first()
        graph.show()
        graph.go(GalleryRoute)
    }

    private fun photo(number: Int) = compose.onNodeWithContentDescription("Fotoğraf $number")

    private fun page(number: Int) = compose.onNodeWithContentDescription("Sayfa $number")

    private fun press(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    private fun stateIs(value: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)

    private fun openPdf() {
        graph.show()
        graph.go(GalleryRoute)
        graph.go(PdfPagesRoute("content://test/deneme.pdf"))
    }

    @Test
    @Covers("EKL-04")
    fun tappingNumbersThePhotosAndSecondTapRenumbers() {
        openGallery(3)

        photo(2).performClick()
        photo(1).performClick()
        photo(3).performClick()
        photo(2).assertIsOn().assert(stateIs("1. sırada seçili"))
        photo(1).assert(stateIs("2. sırada seçili"))
        photo(3).assert(stateIs("3. sırada seçili"))

        photo(2).performClick()

        photo(2).assertIsOff().assert(stateIs("Seçili değil"))
        photo(1).assert(stateIs("1. sırada seçili"))
        photo(3).assert(stateIs("2. sırada seçili"))
    }

    @Test
    @Covers("EKL-05")
    fun selectedPhotosAreQueuedInOrderAndTheQueueOpens() {
        openGallery(3)
        compose.onNodeWithText("0 fotoğrafı işle").assertIsNotEnabled()

        photo(2).performClick()
        photo(1).performClick()
        press("2 fotoğrafı işle")

        assertEquals(listOf(HOME, QUEUE), graph.stack())
        assertEquals(listOf(listOf(fakeUri(2), fakeUri(1))), graph.intake.calls.map { it.images })
        assertEquals(PhotoSource.GALLERY, graph.intake.calls.single().source)
    }

    @Test
    @Covers("EKL-06")
    fun allowAsksForThePhotoPermission() {
        openGallery(0, granted = false)

        press("İzin ver")

        val launch = graph.system.launches.single()
        assertTrue(launch.contract is ActivityResultContracts.RequestMultiplePermissions)
        assertArrayEquals(galleryPermissions(), launch.input as Array<*>)
    }

    @Test
    @Covers("EKL-07")
    fun permanentDenialOpensTheAppSettings() {
        graph.system.denyPermissions = true
        openGallery(0, granted = false)
        compose.onNodeWithText("Ayarları aç").assertDoesNotExist()
        press("İzin ver")

        press("Ayarları aç")

        val intent = graph.system.started.single()
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent.action)
        assertEquals("package:${compose.activity.packageName}", intent.dataString)
    }

    @Test
    @Covers("EKL-08")
    fun systemPickerOpensAndItsChoicesAreQueued() {
        openGallery(0, granted = false)

        press("Sistem galerisinden seç")
        press("2 fotoğrafı işle")

        assertTrue(graph.system.launches.single().contract is ActivityResultContracts.PickMultipleVisualMedia)
        assertEquals(listOf(graph.system.pickedPhotos), graph.intake.calls.map { it.images })
        assertEquals(listOf(HOME, QUEUE), graph.stack())
    }

    @Test
    @Covers("EKL-09")
    fun partialAccessAsksAgainAndShowsTheNewChoice() {
        // Kısmi izin Android 14 ile gelir; eski sürümde tam izin sayılan izin yoktur.
        graph.system.granted += Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        graph.system.onPermissionLaunch = { graph.gallery.ids = listOf(1L, 2L) }
        openGallery(1, granted = false)
        photo(2).assertDoesNotExist()

        press("Başka fotoğraf seç")

        assertArrayEquals(galleryPermissions(), graph.system.launches.single().input as Array<*>)
        photo(2).assertExists()
    }

    @Test
    @Covers("EKL-10")
    fun retryReadsThePhotosAgain() {
        graph.gallery.failure = IOException("okunamadı")
        openGallery(2)
        photo(1).assertDoesNotExist()
        graph.gallery.failure = null

        press("Yeniden dene")

        photo(1).assertExists()
        photo(2).assertExists()
    }

    @Test
    @Covers("PDF-01")
    fun pdfBackReturnsToPhotoSelection() {
        openPdf()

        compose.onNodeWithContentDescription("Geri").performClick()
        compose.waitForIdle()

        assertEquals(listOf(HOME, GALLERY), graph.stack())
    }

    @Test
    @Covers("PDF-02")
    fun tappingAPageSelectsAndSecondTapClearsIt() {
        openPdf()
        page(2).assertIsOff()

        page(2).performClick()
        page(2).assertIsOn()
        page(2).performClick()

        page(2).assertIsOff()
        assertEquals(listOf(HOME, GALLERY, PDF), graph.stack())
    }

    @Test
    @Covers("PDF-03")
    fun selectedPagesAreQueued() {
        openPdf()
        compose.onNodeWithText("0 sayfadaki soruları ayır").assertIsNotEnabled()

        page(3).performClick()
        page(1).performClick()
        compose.onNodeWithText("2 sayfadaki soruları ayır").performClick()
        compose.waitUntil(IO_WAIT_MS) { graph.stack().last() == QUEUE }

        assertEquals(listOf(HOME, QUEUE), graph.stack())
        assertEquals(listOf("page-1.jpg", "page-3.jpg"), graph.intake.calls.single().images.map { it.lastPathSegment })
        assertEquals(PhotoSource.PDF, graph.intake.calls.single().source)
    }
}
