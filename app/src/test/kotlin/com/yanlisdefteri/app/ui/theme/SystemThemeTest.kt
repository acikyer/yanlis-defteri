package com.yanlisdefteri.app.ui.theme

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class SystemThemeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun followsLightSystemSetting() = assertEquals(LightAppColors, themeColors())

    @Test
    @Config(qualifiers = "+night")
    fun followsDarkSystemSetting() = assertEquals(DarkAppColors, themeColors())

    private fun themeColors(): AppColors {
        lateinit var colors: AppColors
        compose.setContent { YanlisDefteriTheme { colors = AppTheme.colors } }
        compose.waitForIdle()
        return colors
    }
}
