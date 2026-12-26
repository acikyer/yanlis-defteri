package com.yanlisdefteri.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.core.view.WindowCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    // Ana ekran tema tercihi diskten okununca çizilir.
    @Before
    fun waitForTheme() {
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Defterin boş").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun launchOpensEmptyHome() {
        compose.onNodeWithText("Defterin boş").assertIsDisplayed()
    }

    @Test
    fun blueHeaderUsesLightStatusBarIcons() {
        compose.runOnIdle {
            val window = compose.activity.window
            assertFalse(WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars)
        }
    }

    @Test
    fun applicationProvidesContainer() {
        val application = compose.activity.application as YanlisDefteriApplication

        assertSame(application, application.container.appContext)
    }
}
