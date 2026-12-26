package com.yanlisdefteri.app.ui.scan

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.scan.ScanNotice
import com.yanlisdefteri.app.scan.ScanState
import com.yanlisdefteri.app.testing.captureScreen
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScanScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun found() {
        val question = sampleQuestion()
        capture("scan-found") { TestScanScreen(ScanState.Found(question)) }

        listOf("Olasılık", "Matematik soru bankası, 25 Aralık", "Çözüldü", "Çözülemedi")
            .forEach { compose.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test
    fun foundWithLargeFontStaysUsable() {
        val question = sampleQuestion()
        capture("scan-found-font2") {
            LargeFont { TestScanScreen(ScanState.Found(question, saveFailed = true), torchOn = true) }
        }

        compose.onNodeWithText("Çözüldü").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Çözülemedi").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun foreignCode() {
        capture("scan-foreign") { TestScanScreen(ScanState.Searching(ScanNotice.FOREIGN_CODE)) }

        compose.onNodeWithText("Bu karekod bu uygulamaya ait değil").assertIsDisplayed()
        compose.onNodeWithText("Karekod oku").assertIsDisplayed()
    }

    @Test
    fun permissionDeniedWithLargeFont() =
        capture("scan-denied-font2") {
            LargeFont { TestScanScreen(ScanState.Searching(), camera = CameraStatus.BLOCKED) }
        }

    @Composable
    private fun LargeFont(content: @Composable () -> Unit) {
        val density = LocalDensity.current.density
        CompositionLocalProvider(LocalDensity provides Density(density, 2f), content = content)
    }

    private fun capture(
        name: String,
        content: @Composable () -> Unit,
    ) {
        val files = compose.captureScreen(name) { content() }

        assertTrue(files.all { it.length() > 0 })
    }
}
