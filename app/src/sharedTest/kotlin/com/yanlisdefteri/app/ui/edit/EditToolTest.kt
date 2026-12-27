package com.yanlisdefteri.app.ui.edit

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.captureScreen
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@Suppress("TooManyFunctions") // Her test bir ekran davranışıdır.
@RunWith(AndroidJUnit4::class)
class EditToolTest : EditScreenFixture() {
    @Test
    @Covers("DUZ-05", "DUZ-11")
    fun duz05RotateTurnsImageAndShowsItsSetting() {
        show()
        tool("Döndür").performClick().assertIsSelected()
        assertEquals(1, gateway.previews.last().quarterTurns)

        compose.onNodeWithText("90° döndür").performScrollTo().performClick()
        assertEquals(2, gateway.previews.last().quarterTurns)

        setSlider("Döndür ayarı", -4f)
        assertEquals(-4f, gateway.previews.last().tiltDegrees)
    }

    @Test
    @Covers("DUZ-06")
    fun duz06ShadowToolIsSelectedWithItsSetting() {
        show()
        tool("Netlik").performClick()
        tool("Gölge").assertIsNotSelected().performClick().assertIsSelected()

        compose.onNodeWithContentDescription("Gölge ayarı").assertExists()
        compose.onNodeWithText("Orta").assertExists()
    }

    @Test
    @Covers("DUZ-07")
    fun duz07SharpnessToolShowsItsSetting() {
        show()
        tool("Netlik").performClick().assertIsSelected()

        compose.onNodeWithContentDescription("Netlik ayarı").assertExists()
        compose.onNodeWithText("Kapalı").assertExists()
    }

    @Test
    @Covers("DUZ-08", "DUZ-15")
    fun duz08PenToolTurnsRemovalOnAndRowTogglesIt() {
        show()
        tool("Kalem izi").performClick().assertIsSelected()
        assertTrue(gateway.previews.last().erasePen)
        val row = compose.onNodeWithText("Renkli kalemi sil").performScrollTo().assertIsOn()

        row.performClick().assertIsOff()
        assertFalse(gateway.previews.last().erasePen)
    }

    @Test
    @Covers("DUZ-09")
    fun duz09SliderRedrawsWithNewSetting() {
        show()
        setSlider("Gölge ayarı", 90f)

        assertEquals(AUTOMATIC.copy(shadow = 90), gateway.previews.last())
        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Güçlü")).assertExists()
    }

    @Test
    fun duz10DoneSavesOnceAndContinues() {
        val gate = CompletableDeferred<Unit>()
        gateway.saveGate = gate
        show()
        compose.onNodeWithText("Tamam").performClick()
        compose.onNodeWithText("Kaydediliyor").assertIsNotEnabled().performClick()
        compose.runOnUiThread { gate.complete(Unit) }
        compose.waitForIdle()

        assertEquals(listOf(AUTOMATIC), gateway.applied)
        assertEquals(listOf("edited"), events)
    }

    @Test
    fun duz10FailedSaveExplainsAndStays() {
        gateway.failSave = true
        show()
        compose.onNodeWithText("Tamam").performClick()

        compose.onNodeWithText("Kaydedilemedi", substring = true).assertExists()
        compose.onNodeWithText("Tamam").assertIsEnabled()
        assertTrue(events.isEmpty())
    }

    @Test
    fun qualityLineFollowsDpi() {
        gateway.dpi = 250
        show()
        compose.onNodeWithText("Baskıda yumuşak çıkabilir, 250 dpi").assertExists()
        gateway.dpi = 100
        setSlider("Gölge ayarı", 10f)

        compose.onNodeWithText("Baskı için yetersiz, yeniden çekmen iyi olur, 101 dpi").assertExists()
    }

    @Test
    fun loadFailureCanBeRetriedAndMissingQuestionSaysSo() {
        gateway.failLoad = true
        show()
        compose.onNodeWithText("Açılamadı").assertExists()
        gateway.failLoad = false
        gateway.source = null
        compose.onNodeWithText("Yeniden dene").performClick()

        compose.onNodeWithText("Soru bulunamadı").assertExists()
    }

    @Test
    @Covers("DUZ-16")
    fun duz16RetryReadsThePhotoAgain() {
        gateway.failLoad = true
        show()
        compose.onNodeWithText("Açılamadı").assertExists()
        gateway.failLoad = false

        compose.onNodeWithText("Yeniden dene").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Açılamadı").assertDoesNotExist()
        compose.onNodeWithText("Tamam").assertIsEnabled()
    }

    @Test
    @Covers("DUZ-17")
    fun duz17RetryPreparesThePreviewAgain() {
        gateway.failPreview = true
        show()
        compose.onNodeWithText("Önizleme hazırlanamadı.").assertExists()
        val tried = gateway.previews.size
        gateway.failPreview = false

        compose.onNodeWithText("Yeniden dene").performScrollTo().performClick()
        compose.waitForIdle()

        assertEquals(tried + 1, gateway.previews.size)
        compose.onNodeWithText("Önizleme hazırlanamadı.").assertDoesNotExist()
        compose.onNodeWithText("Baskıya hazır", substring = true).assertExists()
    }

    @Test
    fun captureEdit() {
        val source = gateway.source
        checkNotNull(source)
        val state =
            EditUiState.Ready(
                source,
                AUTOMATIC,
                preview = EditPreview(pageImage(android.graphics.Color.rgb(170, 165, 150)), pageImage(), 320),
            )
        compose.captureScreen("edit") { EditScreen(state, {}) }
    }
}
