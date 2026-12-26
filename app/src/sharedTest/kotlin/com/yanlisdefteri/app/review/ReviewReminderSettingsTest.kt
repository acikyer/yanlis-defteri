package com.yanlisdefteri.app.review

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.testing.awaiting
import com.yanlisdefteri.app.testing.captureScreen
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReviewReminderSettingsTest : ReviewSettingsTestBase() {

    @Test
    fun timeDialogScreenshot() {
        val content = destination(model())
        var open = false
        compose.captureScreen("review-time-dialog", prepare = compose.awaiting {
            if (!open) {
                open = true
                compose.onNodeWithText("Saat").performClick()
            }
            true
        }, content = content)

        compose.onNodeWithText("Tamam").assertExists()
    }

    @Test
    fun timeRowIsDisabledWhenReminderIsOff() {
        show()

        compose.onNodeWithText("Günlük bildirim").performClick().assertIsOff()

        compose.onNodeWithText("Saat").assertIsNotEnabled()
        assertEquals(0, requests)
    }

    @Test
    fun timeDialogConfirmsAndCancels() {
        gateway.settings.value = gateway.settings.value.copy(reminderTime = LocalTime.of(7, 5))
        show()

        compose.onNodeWithText("Saat").performClick()
        compose.onNodeWithText("Vazgeç").performScrollTo().performClick()
        compose.onNodeWithText("Vazgeç").assertDoesNotExist()
        compose.onNodeWithText("Saat").performClick()
        compose.onNodeWithContentDescription(hourLabel(21)).performClick()
        compose.onNodeWithText("Tamam").performScrollTo().performClick()

        compose.onNodeWithText("21.05").assertIsDisplayed()
    }

    @Test
    fun deniedPermissionKeepsReminderOffAndOffersSettings() {
        gateway.settings.value = gateway.settings.value.copy(reminderEnabled = false)
        allowed = false
        grantOnRequest = false
        show()
        compose.onNodeWithText("Ayarları aç").assertDoesNotExist()

        compose.onNodeWithText("Günlük bildirim").performClick()

        compose.onNodeWithText("Günlük bildirim").assertIsOff()
        compose.onNodeWithText("Bildirim izni kapalı olduğu için hatırlatma gelemez.").assertIsDisplayed()
        compose.onNodeWithText("Ayarları aç").performClick()
        assertEquals(1, openedSettings)
        assertEquals(1, requests)
    }

    @Test
    fun grantedPermissionTurnsReminderOn() {
        gateway.settings.value = gateway.settings.value.copy(reminderEnabled = false)
        allowed = false
        show()

        compose.onNodeWithText("Günlük bildirim").performClick().assertIsOn()

        compose.onNodeWithText("Ayarları aç").assertDoesNotExist()
        compose.onNodeWithText("Saat").assertIsEnabled()
    }

    // Saat kadranının erişilebilirlik yazısı cihaz diline göre değişir.
    private fun hourLabel(hour: Int): String {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val id = context.resources.getIdentifier("m3c_time_picker_hour_24h_suffix", "string", context.packageName)
        return context.getString(id, hour)
    }
}
