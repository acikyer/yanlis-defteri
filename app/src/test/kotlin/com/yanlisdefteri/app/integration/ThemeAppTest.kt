package com.yanlisdefteri.app.integration

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.data.settings.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Telefon koyu temadayken ekranın gerçekten çizilen zemin rengi. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "+night")
class ThemeAppTest {
    @get:Rule(order = 0)
    val keyStore = FakeAndroidKeyStore()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val app by lazy { RealApp(compose) }

    @After
    fun tearDown() = app.close()

    private fun open() {
        app.launch()
        app.openSettings()
    }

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
        app.click(option)
        app.waitUntil { dark() == expectDark }
        app.waitUntil { stored() == mode }

        open()

        compose.onNodeWithText(option).assertIsSelected()
        assertEquals(expectDark, dark())
    }

    @Test
    @Covers("AYR-12")
    fun lightAppliesAtOnceAndStays() {
        open()
        assertTrue(dark())

        choose("Açık", ThemeMode.LIGHT, expectDark = false)
    }

    @Test
    @Covers("AYR-13")
    @Config(qualifiers = "+notnight")
    fun darkAppliesAtOnceAndStays() {
        open()
        assertTrue(!dark())

        choose("Koyu", ThemeMode.DARK, expectDark = true)
    }

    @Test
    @Covers("AYR-11")
    fun followingThePhoneAppliesAtOnceAndStays() {
        runBlocking { app.container.themePreference.setMode(ThemeMode.LIGHT) }
        open()
        assertTrue(!dark())

        choose("Telefona uy", ThemeMode.SYSTEM, expectDark = true)
    }
}
