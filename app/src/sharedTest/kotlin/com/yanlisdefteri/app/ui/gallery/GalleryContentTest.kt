package com.yanlisdefteri.app.ui.gallery

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert

@RunWith(AndroidJUnit4::class)
class GalleryContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val harness = GalleryHarness(compose)
    private val events = harness.events

    private fun stateIs(value: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)

    private val design = listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 11L)

    @Test
    fun selectedPhotosShowOrderAndSummary() {
        harness.show(galleryState(selection = design), name = "gallery-selected")

        compose.onNodeWithText("Fotoğraf seç").assertIsDisplayed()
        compose.onNodeWithText("Sayı sınırı yok").assertIsDisplayed()
        compose.onNodeWithText("10 fotoğraf seçildi. Bulanık olan yok.").assertIsDisplayed()
        compose.onNodeWithText("10 fotoğrafı işle").assertIsEnabled()
        compose.onNodeWithContentDescription("Fotoğraf 11").assertIsOn().assert(stateIs("10. sırada seçili"))
        compose.onNodeWithContentDescription("Fotoğraf 10").assertIsOff().assert(stateIs("Seçili değil"))
    }

    @Test
    fun everyButtonReportsItsEvent() {
        harness.show(galleryState(selection = listOf(2L)))

        compose.onNodeWithContentDescription("Geri").performClick()
        compose.onNodeWithText("PDF’ten al").performClick()
        compose.onNodeWithContentDescription("Kamerayı aç").performClick()
        compose.onNodeWithContentDescription("Fotoğraf 1").performClick()
        compose.onNodeWithText("1 fotoğrafı işle").performClick()

        assertEquals(listOf("back", "pdf", "camera", "toggle 1", "submit"), events)
    }

    @Test
    fun blurryPhotosAreCountedAndMarkedInState() {
        val measured = mapOf(1L to true, 2L to false, 3L to true)
        harness.show(galleryState(selection = listOf(1L, 2L, 3L), measured = measured), name = "gallery-blurry")

        compose.onNodeWithText("3 fotoğraf seçildi. 2 tanesi bulanık.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Fotoğraf 1").assert(stateIs("1. sırada seçili, bulanık"))
        compose.onNodeWithContentDescription("Fotoğraf 2").assert(stateIs("2. sırada seçili"))
    }

    @Test
    fun measuringDoesNotBlockSubmit() {
        harness.show(galleryState(selection = listOf(1L), measured = emptyMap()))

        compose.onNodeWithText("1 fotoğraf seçildi. Netliğe bakılıyor.").assertIsDisplayed()
        compose.onNodeWithText("1 fotoğrafı işle").assertIsEnabled()
    }

    @Test
    fun nothingSelectedDisablesSubmit() {
        harness.show(galleryState())

        compose.onNodeWithText("Henüz fotoğraf seçmedin.").assertIsDisplayed()
        compose.onNodeWithText("0 fotoğrafı işle").assertIsNotEnabled()
    }

    @Test
    fun importingShowsProgressAndLocksSelection() {
        harness.show(galleryState(selection = listOf(1L)).copy(importing = true), name = "gallery-importing")

        compose.onNodeWithText("Fotoğraflar ekleniyor").assertIsDisplayed()
        compose.onNodeWithText("1 fotoğrafı işle").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Fotoğraf 1").assertIsNotEnabled()
    }

    @Test
    fun importFailuresAreExplained() {
        harness.show(galleryState(selection = listOf(1L)).copy(failure = GalleryFailure.ALL_UNREADABLE))

        compose.onNodeWithText("Seçtiğin fotoğraflar okunamadı. Başka fotoğraf seç.").assertIsDisplayed()
    }

    @Test
    fun savingFailureIsExplained() {
        harness.show(galleryState(selection = listOf(1L)).copy(failure = GalleryFailure.NOT_SAVED))

        compose.onNodeWithText("Fotoğraflar eklenemedi. Telefonda yer açıp yeniden dene.").assertIsDisplayed()
    }









    @Test
    fun thousandsOfPhotosScrollToTheEnd() {
        harness.show(galleryState(count = 3000))

        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(2999)

        compose.onNodeWithContentDescription("Fotoğraf 3000").assertIsDisplayed()
    }

}
