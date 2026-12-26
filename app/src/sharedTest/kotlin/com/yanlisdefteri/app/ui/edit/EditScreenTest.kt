package com.yanlisdefteri.app.ui.edit

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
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
    fun duz03BeforeAfterFollowsDragAndSetProgress() {
        show()
        assertEquals(0.5f, splitValue())

        compose.onNodeWithContentDescription("Önce ve sonra").performTouchInput { swipeRight(centerX, right - 1) }
        assertTrue(splitValue() > 0.9f)

        setSlider("Önce ve sonra", 0.2f)
        assertEquals(0.2f, splitValue())
    }
}
