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
class ReviewSettingsScreenTest : ReviewSettingsTestBase() {

    @Test
    fun matchesDrawing() {
        compose.captureScreen("review-settings", content = destination(model()))

        compose.onNodeWithText("10 soru").assertIsDisplayed()
        compose.onNodeWithText("Günlük bildirim").assertIsOn()
        compose.onNodeWithText("18.00").assertIsDisplayed()
        compose.onNodeWithText("30").assertIsDisplayed()
        compose.onNodeWithText("Üst üste 3 kez çözülen soru öğrenildi sayılır.").assertExists()
    }

    @Test
    fun goalStaysInRangeAndIsSavedOnlyWithSaveButton() {
        gateway.settings.value = gateway.settings.value.copy(dailyGoal = 2)
        show()

        compose.onNodeWithContentDescription("Azalt").performClick().assertIsNotEnabled()
        compose.onNodeWithText("1 soru").assertIsDisplayed()
        compose.onNodeWithContentDescription("Artır").performClick()
        compose.onNodeWithContentDescription("Artır").performClick()
        assertEquals(emptyList<ReviewSettings>(), gateway.saves)

        compose.onNodeWithText("Kaydet").performClick()

        compose.waitUntil(5_000) { closed == 1 }
        assertEquals(3, gateway.saves.single().dailyGoal)
        assertEquals(1, rescheduled)
    }

    @Test
    fun upperGoalDisablesIncrease() {
        gateway.settings.value = gateway.settings.value.copy(dailyGoal = 50)
        show()

        compose.onNodeWithContentDescription("Artır").assertIsNotEnabled()
    }

    @Test
    fun backLeavesWithoutSaving() {
        show()
        compose.onNodeWithContentDescription("Artır").performClick()

        compose.onNodeWithContentDescription("Geri").performClick()

        assertEquals(1, closed)
        assertEquals(emptyList<ReviewSettings>(), gateway.saves)
    }

    @Test
    fun failedSaveStaysOnScreen() {
        gateway.failWrites = true
        show()

        compose.onNodeWithText("Kaydet").performClick()

        waitFor("Ayar kaydedilemedi. Yeniden kaydet.")
        compose.onNodeWithText("Kaydet").assertIsEnabled()
        assertEquals(0, closed)
        assertEquals(0, rescheduled)
    }

    @Test
    fun doubleTapSavesOnce() {
        val gate = CompletableDeferred<Unit>().also { gateway.writeGate = it }
        show()

        compose.onNodeWithText("Kaydet").performClick()
        compose.onNodeWithText("Kaydet").assertIsNotEnabled().performClick()
        compose.runOnIdle { gate.complete(Unit) }

        compose.waitUntil(5_000) { closed == 1 }
        assertEquals(1, gateway.saves.size)
    }
}
