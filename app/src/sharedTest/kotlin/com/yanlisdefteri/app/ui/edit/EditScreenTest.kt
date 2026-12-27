package com.yanlisdefteri.app.ui.edit

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EditScreenTest : EditScreenFixture() {
    @Test
    fun duz01BackLeavesDirectlyWhenNothingChanged() {
        show()
        compose.onNodeWithContentDescription("Geri").performClick()

        assertEquals(listOf("back"), events)
    }

    @Test
    fun duz01BackAsksBeforeDroppingChanges() {
        show()
        tool("Kalem izi").performClick()
        compose.onNodeWithContentDescription("Geri").performClick()
        compose.onNodeWithText("Düzeltmeye devam et").performClick()
        assertTrue(events.isEmpty())

        compose.onNodeWithContentDescription("Geri").performClick()
        compose.onNodeWithText("Kaydetmeden çık").performClick()

        assertEquals(listOf("back"), events)
        assertTrue(gateway.applied.isEmpty())
    }

    @Test
    fun duz02ShowOriginalRemovesEveryCorrectionAndCanRestore() {
        show()
        compose.onNodeWithContentDescription("Orijinale dön").assertIsEnabled().performClick()

        compose.onNodeWithContentDescription("Orijinale dön").assertIsNotEnabled()
        compose.onNodeWithText("Orijinal fotoğraf gösteriliyor, düzeltme uygulanmadı.").assertExists()
        assertEquals(EditSettings(useOriginal = true), gateway.previews.last())

        compose.onNodeWithText("Otomatik düzeltmeyi geri getir").performScrollTo().performClick()

        assertEquals(AUTOMATIC, gateway.previews.last())
        compose.onNodeWithContentDescription("Orijinale dön").assertIsEnabled()
    }

    @Test
    @Covers("DUZ-03")
    fun duz03BeforeAfterFollowsDragAndSetProgress() {
        show()
        assertEquals(0.5f, splitValue())

        compose.onNodeWithContentDescription("Önce ve sonra").performTouchInput { swipeRight(centerX, right - 1) }
        assertTrue(splitValue() > 0.9f)

        setSlider("Önce ve sonra", 0.2f)
        assertEquals(0.2f, splitValue())
    }

    @Test
    fun duz01SystemBackAsksBeforeDroppingChanges() {
        show()
        tool("Kalem izi").performClick()
        compose.waitForIdle()
        compose.runOnUiThread { host.pressBack() }
        compose.waitForIdle()

        compose.onNodeWithText("Değişiklikler kaydedilmedi").assertExists()
        assertTrue(events.isEmpty())
    }

    @Test
    fun duz04CropWithUnsavedChangesShowsProgressThenOpens() {
        val gate = CompletableDeferred<Unit>()
        gateway.saveGate = gate
        show()
        tool("Kalem izi").performClick()
        tool("Kırp").performClick()

        compose.onNodeWithText("Kaydediliyor").assertIsNotEnabled()
        assertTrue(events.isEmpty())
        compose.runOnUiThread { gate.complete(Unit) }
        compose.waitForIdle()

        assertEquals(listOf("crop 7"), events)
        assertEquals(1, gateway.applied.size)
    }

    @Test
    fun duz04FailedSaveExplainsAndKeepsCropClosed() {
        gateway.failSave = true
        show()
        tool("Kalem izi").performClick()
        tool("Kırp").performClick()

        compose.onNodeWithText("Kaydedilemedi", substring = true).assertExists()
        assertTrue(events.isEmpty())
    }

    @Test
    fun duz09FailedPreviewHidesTheStaleQualityLine() {
        show()
        compose.onNodeWithText("Baskıya hazır, 320 dpi").assertExists()
        gateway.failPreview = true
        setSlider("Gölge ayarı", 90f)

        compose.onNodeWithText("Önizleme hazırlanamadı.").assertExists()
        compose.onNodeWithText("Yeniden dene").assertExists()
        compose.onNodeWithText("dpi", substring = true).assertDoesNotExist()
    }

    @Test
    fun duz10SaveFinishingInBackgroundContinuesOnReturn() {
        val gate = CompletableDeferred<Unit>()
        gateway.saveGate = gate
        show()
        compose.onNodeWithText("Tamam").performClick()
        compose.runOnUiThread {
            host.moveTo(Lifecycle.State.CREATED)
            gate.complete(Unit)
        }
        compose.waitForIdle()
        assertTrue(events.isEmpty())

        compose.runOnUiThread { host.moveTo(Lifecycle.State.RESUMED) }
        compose.waitForIdle()

        assertEquals(listOf("edited"), events)
    }
}
