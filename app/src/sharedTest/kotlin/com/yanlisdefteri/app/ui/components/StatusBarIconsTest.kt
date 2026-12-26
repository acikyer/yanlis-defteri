package com.yanlisdefteri.app.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.core.view.WindowCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StatusBarIconsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var first by mutableStateOf<Boolean?>(null)
    private var second by mutableStateOf<Boolean?>(null)

    @Test
    fun oldScreenLeavingLastKeepsNewScreensIcons() {
        show()
        assertDarkIcons(true)

        compose.runOnUiThread { first = false }
        assertDarkIcons(false)
        compose.runOnUiThread { second = false }
        assertDarkIcons(false)
        compose.runOnUiThread { first = null }
        assertDarkIcons(false)
        compose.runOnUiThread { second = null }
        assertDarkIcons(true)
    }

    @Test
    fun latestActiveRequestWinsEvenAfterOlderOneChanges() {
        show()

        compose.runOnUiThread { first = false }
        compose.waitForIdle()
        compose.runOnUiThread { second = true }
        assertDarkIcons(true)
        compose.runOnUiThread { first = true }
        compose.waitForIdle()
        compose.runOnUiThread { first = false }
        assertDarkIcons(true)
        compose.runOnUiThread { second = null }
        assertDarkIcons(false)
    }

    private fun show() {
        compose.setContent {
            YanlisDefteriTheme(darkTheme = false) {
                first?.let { StatusBarIcons(it) }
                second?.let { StatusBarIcons(it) }
            }
        }
    }

    private fun assertDarkIcons(expected: Boolean) {
        compose.runOnIdle {
            val window = compose.activity.window
            assertEquals(expected, WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars)
        }
    }
}
