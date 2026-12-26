package com.yanlisdefteri.app.review

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.captureScreen
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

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
}
