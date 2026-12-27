package com.yanlisdefteri.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.view.WindowCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val WAIT_MS = 5_000L

@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun waitFor(text: String) =
        compose.waitUntil(WAIT_MS) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    // Ana ekran tema tercihi diskten okununca çizilir.
    @Before
    fun waitForHome() = waitFor("İlk yanlışını ekle")

    @Test
    fun launchOpensWelcomeHomeWithBottomBar() {
        waitFor("İlk yanlışını ekle")
        compose.onNodeWithText("İlk yanlışını ekle").assertIsDisplayed()
        compose.onNodeWithContentDescription("Soru ekle").assertIsDisplayed()
    }

    @Test
    fun notebookTabReadsTheEmptyStoredNotebook() {
        compose.onNodeWithText("Defter").performClick()

        waitFor("Defterin boş")
        compose.onNodeWithText("0 soru").assertIsDisplayed()
    }

    @Test
    fun a4TabOpensTheEmptyPaperAndLeadsToTheNotebook() {
        compose.onNodeWithText("A4").performClick()
        waitFor("A4 hazırla")
        compose.onNodeWithText("Önizle").assertIsNotEnabled()

        compose.onNodeWithText("Soru ekle").performClick()

        waitFor("Defterin boş")
    }

    @Test
    fun blueHeaderUsesLightStatusBarIcons() {
        compose.runOnIdle {
            val window = compose.activity.window
            assertFalse(WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars)
        }
    }

    @Test
    fun containerKeepsASingleCorrectionSetup() {
        val container = (compose.activity.application as YanlisDefteriApplication).container

        assertSame(container.correction, container.correction)
    }

    @Test
    fun applicationProvidesContainer() {
        val application = compose.activity.application as YanlisDefteriApplication

        assertSame(application, application.container.appContext)
    }
}
