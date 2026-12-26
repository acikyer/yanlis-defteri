package com.yanlisdefteri.app.ui.scan

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.scan.ScanState
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.ui.notebook.SynchronousImages
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScanLandscapeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun panelSitsBesideCodeInLandscape() {
        val question = sampleQuestion()
        val files =
            compose.captureScreen("scan-landscape") {
                CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                    Box(Modifier.requiredSize(640.dp, 320.dp)) { TestScanScreen(ScanState.Found(question)) }
                }
            }

        compose.onNodeWithText("Çözüldü").assertIsDisplayed()
        assertTrue(files.all { it.length() > 0 })
    }

    @Test
    fun answersAreReachableInShortWideWindowWithLargeFont() {
        val recorded = RecordedActions()
        val question = sampleQuestion()
        compose.setContent {
            // Küçük yoğunluk, 640x320 dp alanı dikey cihaz ekranına da sığdırır.
            CompositionLocalProvider(LocalDensity provides Density(0.5f, 2f)) {
                YanlisDefteriTheme {
                    Box(Modifier.requiredSize(640.dp, 320.dp)) {
                        SynchronousImages { TestScanScreen(ScanState.Found(question), actions = recorded.actions) }
                    }
                }
            }
        }

        compose.onNodeWithText("Çözüldü").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText("Çözülemedi").performScrollTo().assertIsDisplayed().performClick()

        assertEquals(listOf("answer true", "answer false"), recorded.events)
    }
}
