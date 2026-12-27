package com.yanlisdefteri.app.ui.settings

import android.app.UiModeManager
import android.graphics.drawable.ColorDrawable
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.core.view.WindowCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.ui.theme.AppColors
import com.yanlisdefteri.app.ui.theme.AppTheme
import com.yanlisdefteri.app.ui.theme.DarkAppColors
import com.yanlisdefteri.app.ui.theme.LightAppColors
import com.yanlisdefteri.app.ui.theme.ThemedApp
import com.yanlisdefteri.data.settings.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowUIModeManager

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

    @Test
    @Config(sdk = [31])
    fun choiceIsReportedToThePlatform() {
        show()
        preference.mode.value = ThemeMode.DARK
        assertNightMode(UiModeManager.MODE_NIGHT_YES)
        preference.mode.value = ThemeMode.LIGHT
        assertNightMode(UiModeManager.MODE_NIGHT_NO)
        preference.mode.value = ThemeMode.SYSTEM
        assertNightMode(UiModeManager.MODE_NIGHT_AUTO)
    }

    @Test
    @Config(sdk = [31])
    fun unchangedChoiceIsNotReportedAgainAfterRecreation() {
        preference.mode.value = ThemeMode.DARK
        val restoration = StateRestorationTester(compose)
        restoration.setContent { ThemedApp(preference) {} }
        assertNightMode(UiModeManager.MODE_NIGHT_YES)
        val manager = compose.activity.getSystemService(UiModeManager::class.java)
        compose.runOnIdle { manager.setApplicationNightMode(UiModeManager.MODE_NIGHT_NO) }

        restoration.emulateSavedInstanceStateRestore()

        assertNightMode(UiModeManager.MODE_NIGHT_NO)
    }

    @Test
    @Config(sdk = [30])
    fun olderAndroidPaintsTheWindowWithTheChosenTheme() {
        preference.mode.value = ThemeMode.DARK
        show()
        assertWindowColor(DarkAppColors)
        preference.mode.value = ThemeMode.LIGHT
        assertWindowColor(LightAppColors)
    }

    private fun assertNightMode(expected: Int) {
        compose.runOnIdle {
            val manager = compose.activity.getSystemService(UiModeManager::class.java)
            assertEquals(expected, (Shadow.extract<Any>(manager) as ShadowUIModeManager).applicationNightMode)
        }
    }

    private fun assertWindowColor(expected: AppColors) {
        compose.runOnIdle {
            val background = compose.activity.window.decorView.background as ColorDrawable
            assertEquals(expected.background.toArgb(), background.color)
        }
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
