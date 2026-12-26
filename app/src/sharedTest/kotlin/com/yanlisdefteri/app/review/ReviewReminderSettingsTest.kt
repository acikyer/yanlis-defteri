package com.yanlisdefteri.app.review

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalTime

@RunWith(AndroidJUnit4::class)
class ReviewReminderSettingsTest : ReviewSettingsTestBase() {

    @Test
    fun timeDialogScreenshot() {
        val content = destination(model())
        var open = false
        compose.captureScreen("review-time-dialog", ready = {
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
        compose.onNodeWithContentDescription("21 hours").performClick()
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
}
