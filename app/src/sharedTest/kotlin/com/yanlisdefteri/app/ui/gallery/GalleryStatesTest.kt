package com.yanlisdefteri.app.ui.gallery

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.testing.drawPaper
import com.yanlisdefteri.app.testing.fakeUri
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

@RunWith(AndroidJUnit4::class)
class GalleryStatesTest {
    @get:Rule
    val compose = createComposeRule()

    private val harness = GalleryHarness(compose)
    private val events = harness.events

    @Test
    fun missingPermissionOffersGrantAndSystemGallery() {
        harness.show(GalleryUiState(access = GalleryAccess.NONE), name = "gallery-no-permission")

        compose.onNodeWithText("İzin ver").performClick()
        compose.onNodeWithText("Sistem galerisinden seç").performClick()
        compose.onNodeWithText("Ayarları aç").assertDoesNotExist()
        compose.onNodeWithText("0 fotoğrafı işle").assertDoesNotExist()
        assertEquals(listOf("request", "system"), events)
    }

    @Test
    fun permanentDenialOffersSettings() {
        harness.show(GalleryUiState(access = GalleryAccess.NONE), permanentlyDenied = true, name = "gallery-denied")

        compose.onNodeWithText("Ayarları aç").performClick()
        compose.onNodeWithText("Sistem galerisinden seç").performClick()
        compose.onNodeWithText("İzin ver").assertDoesNotExist()
        assertEquals(listOf("settings", "system"), events)
    }

    @Test
    fun systemPickerChoicesCanBeSubmittedWithoutPermission() {
        val picked = listOf(GalleryPhoto(-1, fakeUri(1)))
        harness.show(
            GalleryUiState(access = GalleryAccess.NONE, picked = picked, selection = listOf(-1L), measured = mapOf(-1L to false)),
            name = "gallery-picked",
        )

        compose.onNodeWithText("1 fotoğrafı işle").performClick()
        assertEquals(listOf("submit"), events)
    }

    @Test
    fun partialAccessCanBeExtended() {
        harness.show(galleryState(count = 3).copy(access = GalleryAccess.PARTIAL), name = "gallery-partial")

        compose.onNodeWithText("Yalnız seçtiğin fotoğraflar görünüyor").assertIsDisplayed()
        compose.onNodeWithText("Başka fotoğraf seç").performClick()
        assertEquals(listOf("request"), events)
    }

    @Test
    fun emptyGallerySaysSo() {
        harness.show(galleryState(count = 0), name = "gallery-empty")

        compose.onNodeWithText("Fotoğraf yok").assertIsDisplayed()
        compose.onNodeWithText("0 fotoğrafı işle").assertIsNotEnabled()
    }

    @Test
    fun loadingIsAnnounced() {
        harness.show(GalleryUiState(access = GalleryAccess.FULL, loading = true), name = "gallery-loading")

        compose.onNodeWithText("Fotoğraflar yükleniyor").assertIsDisplayed()
        compose.onNodeWithText("Fotoğraf yok").assertDoesNotExist()
    }

    @Test
    fun loadFailureCanBeRetried() {
        harness.show(GalleryUiState(access = GalleryAccess.FULL, loadFailed = true), name = "gallery-failed")

        compose.onNodeWithText("Fotoğraflar okunamadı. Yeniden dene.").assertIsDisplayed()
        compose.onNodeWithText("Yeniden dene").performClick()
        assertEquals(listOf("retry"), events)
    }

    @Test
    fun unreadableThumbnailShowsPlaceholder() {
        harness.show(galleryState(count = 1), readable = false, name = "gallery-unreadable")

        compose.onNodeWithContentDescription("Görsel açılamadı", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun largeFontKeepsHeaderAndSubmitVisible() {
        compose.captureScreen("gallery-large-font") {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.5f)) {
                GalleryContent(
                    state = galleryState(selection = listOf(1L)),
                    permanentlyDenied = false,
                    loadThumbnail = { _, _ -> drawPaper(170, 218, 1) },
                    actions = harness.actions,
                )
            }
        }

        compose.onNodeWithText("Fotoğraf seç").assertIsDisplayed()
        compose.onNodeWithText("PDF’ten al").assertIsDisplayed()
        compose.onNodeWithContentDescription("Kamerayı aç").assertIsDisplayed()
        compose.onNodeWithText("1 fotoğrafı işle").assertIsDisplayed()
    }
}
