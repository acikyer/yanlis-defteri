package com.yanlisdefteri.app.e2e

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import com.yanlisdefteri.data.settings.UserPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import androidx.compose.material3.R as MaterialR

private const val DEFAULT_GOAL = 10
private const val MAX_GOAL = 50
private const val DEFAULT_TIME = "18.00"
private val timeFormat = DateTimeFormatter.ofPattern("HH.mm")

/** Gerçek ayar deposuyla "Tekrar hedefi" ekranının ortak adımları. */
abstract class ReviewGoalE2eBase : SettingsE2eBase() {
    protected fun openGoal() {
        launchSettings()
        openGoalFromSettings()
    }

    protected fun openGoalFromSettings() {
        pressText("Tekrar hedefi")
        waitText("Günde")
    }

    protected fun preferences(): UserPreferences =
        runBlocking {
            app.data.settings.settings
                .first()
                .preferences
        }

    protected fun assertGoalShown(goal: Int) = shown("$goal soru")

    protected fun assertTimeShown(time: String) {
        waitUntil { compose.onAllNodes(hasText("Saat") and hasText(time)).fetchSemanticsNodes().size == 1 }
    }

    protected fun assertDialogClosed() {
        waitGone("Tamam")
        absent("Vazgeç")
    }

    /** Saat penceresini açar ve kadranda [hour] saatine dokunur. */
    protected fun pickHour(hour: Int) {
        scrollClick("Saat")
        waitText("Tamam")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        // Kadranın erişilebilirlik yazısı cihaz diline göre değişir.
        val label = context.getString(MaterialR.string.m3c_time_picker_hour_24h_suffix, hour)
        waitDescription(label)
        compose.onNodeWithContentDescription(label).performClick()
        compose.waitForIdle()
    }

    protected fun time(hour: Int): String = LocalTime.of(hour, 0).format(timeFormat)
}

@RunWith(AndroidJUnit4::class)
open class ReviewGoalE2eTest : ReviewGoalE2eBase() {
    // Saat kadranı sistem bileşenidir; listede yalnız pencerenin düğmeleri vardır.
    @Test
    fun timeDialogButtonsStayOnScreen() {
        openGoal()
        pickHour(21)

        compose.onNodeWithText("Tamam").assertIsDisplayed()
        compose.onNodeWithText("Vazgeç").assertIsDisplayed()
    }

    @Test
    @Covers("TEK-01")
    fun backReturnsToSettingsWithoutSaving() {
        openGoal()
        val before = preferences()
        tap("Artır")
        pickHour(21)
        scrollClick("Tamam")
        scrollClick("Günlük bildirim")

        tap("Geri")

        waitText("Günde $DEFAULT_GOAL soru, bildirim $DEFAULT_TIME")
        assertEquals(before, preferences())
        openGoalFromSettings()
        assertGoalShown(DEFAULT_GOAL)
        assertTimeShown(DEFAULT_TIME)
    }

    private fun openGoalWith(goal: Int) {
        runBlocking { app.data.settings.updatePreferences { it.copy(dailyGoal = goal) } }
        openGoal()
        assertGoalShown(goal)
    }

    @Test
    @Covers("TEK-02")
    fun decreaseLowersTheGoalAndStopsAtTheMinimum() {
        openGoalWith(2)
        compose.onNodeWithContentDescription("Azalt").assertIsEnabled()

        tap("Azalt")

        assertGoalShown(1)
        compose.onNodeWithContentDescription("Azalt").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Artır").assertIsEnabled()
    }

    @Test
    @Covers("TEK-03")
    fun increaseRaisesTheGoalAndStopsAtTheMaximum() {
        openGoalWith(MAX_GOAL - 1)
        compose.onNodeWithContentDescription("Artır").assertIsEnabled()

        tap("Artır")

        assertGoalShown(MAX_GOAL)
        compose.onNodeWithContentDescription("Artır").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Azalt").assertIsEnabled()
    }

    @Test
    @Covers("TEK-05", "TEK-08")
    fun confirmingTheTimeShowsItOnTheRow() {
        openGoal()
        assertTimeShown(DEFAULT_TIME)

        pickHour(21)
        compose.onNodeWithText("Vazgeç").assertExists()
        scrollClick("Tamam")

        assertDialogClosed()
        assertTimeShown(time(21))
    }

    @Test
    @Covers("TEK-09")
    fun cancellingKeepsTheTime() {
        openGoal()
        pickHour(7)

        scrollClick("Vazgeç")

        assertDialogClosed()
        assertTimeShown(DEFAULT_TIME)
    }

    @Test
    fun screenHasOnlyListedReachableElements() {
        openGoal()
        val expected = (1..6).map { "TEK-0$it" }

        val result =
            ScreenAuditor(
                compose,
                listOf("Tekrar hedefi ve bildirim"),
                expected,
                fragmentCodes = setOf("TEK-04", "TEK-05"),
            ).audit()

        assertEquals(expected, result.matched.map { it.code }.filter { it in expected }.sorted())
    }
}
