package com.yanlisdefteri.app.review

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.MainActivity
import com.yanlisdefteri.app.review.reminder.EXTRA_OPEN_REVIEW
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val WAIT_MS = 10_000L

@RunWith(AndroidJUnit4::class)
class OpenReviewIntentTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private fun plain() = Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)

    private fun fromNotification() = plain().putExtra(EXTRA_OPEN_REVIEW, true)

    private fun waitFor(text: String) =
        compose.waitUntil(WAIT_MS) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun assertHome() {
        waitFor("İlk yanlışını ekle")
        compose.onNodeWithText("Ana ekrana dön").assertDoesNotExist()
    }

    private fun ActivityScenario<MainActivity>.deliver(intent: Intent) {
        onActivity { InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(it, intent) }
        compose.waitForIdle()
    }

    @Test
    fun coldStartOpensCardModeAndClosingReturnsHomeAfterRecreationToo() {
        ActivityScenario.launch<MainActivity>(fromNotification()).use { scenario ->
            waitFor("Ana ekrana dön")
            compose.onNodeWithText("Ana ekrana dön").performClick()
            assertHome()

            scenario.recreate()

            assertHome()
        }
    }

    @Test
    fun runningAppOpensOneCopyEvenWhenTappedTwice() {
        ActivityScenario.launch<MainActivity>(plain()).use { scenario ->
            assertHome()
            scenario.deliver(fromNotification())
            waitFor("Ana ekrana dön")
            scenario.deliver(fromNotification())

            compose.onNodeWithText("Ana ekrana dön").performClick()

            assertHome()
        }
    }

    @Test
    fun notificationFromAnotherTabClosesBackToHome() {
        ActivityScenario.launch<MainActivity>(plain()).use { scenario ->
            assertHome()
            compose.onNodeWithText("Defter").performClick()
            waitFor("Defterin boş")

            scenario.deliver(fromNotification())
            waitFor("Ana ekrana dön")
            compose.onNodeWithText("Ana ekrana dön").performClick()

            assertHome()
        }
    }

    @Test
    fun launcherReusesTheActivityStartedByTheNotification() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val info = context.packageManager.getActivityInfo(ComponentName(context, MainActivity::class.java), 0)

        assertEquals(ActivityInfo.LAUNCH_SINGLE_TASK, info.launchMode)
    }

    @Test
    fun relaunchFromRecentsDoesNotRepeatTheRequest() {
        assertTrue(fromNotification().asksForReview())
        assertFalse(plain().asksForReview())
        assertFalse(fromNotification().addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY).asksForReview())
    }
}
