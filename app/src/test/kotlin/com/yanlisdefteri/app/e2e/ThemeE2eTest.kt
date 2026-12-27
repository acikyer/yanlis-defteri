package com.yanlisdefteri.app.e2e

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.app.testing.seed.Seeded
import com.yanlisdefteri.data.settings.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Telefon koyu temadayken ekranın gerçekten çizilen zemin rengi. */
@RunWith(AndroidJUnit4::class)
@Seeded(Seed.EMPTY)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "+night")
class ThemeE2eTest : SettingsE2eBase() {
    // Sol kenar her zaman ekran zeminidir.
    private fun dark(): Boolean {
        compose.waitForIdle()
        val pixels = compose.onRoot().captureToImage().toPixelMap()
        return pixels[2, pixels.height / 2].luminance() < 0.5f
    }

    private fun stored() =
        runBlocking {
            app.container.themePreference.mode
                .first()
        }

    private fun choose(
        option: String,
        mode: ThemeMode,
        expectDark: Boolean,
    ) {
        pressText(option)
        waitUntil { dark() == expectDark }
        waitUntil { stored() == mode }

        launchSettings()

        await(hasText(option) and isSelected())
        assertEquals(expectDark, dark())
    }

    @Test
    @Covers("AYR-12")
    fun lightAppliesAtOnceAndStays() {
        launchSettings()
        assertTrue(dark())

        choose("Açık", ThemeMode.LIGHT, expectDark = false)
    }

    @Test
    @Covers("AYR-13")
    @Config(qualifiers = "+notnight")
    fun darkAppliesAtOnceAndStays() {
        launchSettings()
        assertTrue(!dark())

        choose("Koyu", ThemeMode.DARK, expectDark = true)
    }

    @Test
    @Covers("AYR-11")
    fun followingThePhoneAppliesAtOnceAndStays() {
        runBlocking { app.container.themePreference.setMode(ThemeMode.LIGHT) }
        launchSettings()
        assertTrue(!dark())

        choose("Telefona uy", ThemeMode.SYSTEM, expectDark = true)
    }
}
