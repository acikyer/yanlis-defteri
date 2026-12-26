package com.yanlisdefteri.app.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.core.view.WindowCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.settings.ThemeMode
import com.yanlisdefteri.app.ui.theme.AppColors
import com.yanlisdefteri.app.ui.theme.AppTheme
import com.yanlisdefteri.app.ui.theme.DarkAppColors
import com.yanlisdefteri.app.ui.theme.LightAppColors
import com.yanlisdefteri.app.ui.theme.ThemedApp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class ThemedAppTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val preference = FakeThemePreference()
    private var colors: AppColors? = null

    private fun show() = compose.setContent { ThemedApp(preference) { colors = AppTheme.colors } }

    @Test
    fun choiceAppliesImmediatelyWithMatchingSystemBarIcons() {
        show()
        assertTheme(dark = false)

        preference.mode.value = ThemeMode.DARK
        assertTheme(dark = true)
        preference.mode.value = ThemeMode.LIGHT
        assertTheme(dark = false)
    }

    @Test
    @Config(qualifiers = "+night")
    fun lightChoiceOnDarkPhoneStaysVisible() {
        show()
        assertTheme(dark = true)

        preference.mode.value = ThemeMode.LIGHT
        assertTheme(dark = false)
        preference.mode.value = ThemeMode.SYSTEM
        assertTheme(dark = true)
    }

    private fun assertTheme(dark: Boolean) {
        compose.runOnIdle {
            val window = compose.activity.window
            val bars = WindowCompat.getInsetsController(window, window.decorView)
            assertEquals(if (dark) DarkAppColors else LightAppColors, colors)
            assertEquals(!dark, bars.isAppearanceLightStatusBars)
            assertEquals(!dark, bars.isAppearanceLightNavigationBars)
        }
    }
}
