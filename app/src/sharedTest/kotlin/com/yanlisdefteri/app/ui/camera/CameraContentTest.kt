package com.yanlisdefteri.app.ui.camera

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.camera.FrameHint
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CameraContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val ready = CameraStatus.Ready(hasFlash = true)

    @Composable
    private fun Screen(
        state: CameraUiState = CameraUiState(),
        permission: PermissionState = PermissionState.GRANTED,
        status: CameraStatus = ready,
        actions: CameraActions = CameraActions(),
    ) {
        CameraContent(state, permission, status, { sampleReport }, actions) { FakePage() }
    }

    private fun capture(
        name: String,
        content: @Composable () -> Unit,
    ) {
        assertTrue(compose.captureScreen(name, content = content).all { it.length() > 0 })
    }

    @Test
    fun normalModeShowsWarningCounterAndLargeShutter() {
        val thumbnail = sampleThumbnail()
        capture("camera-normal") {
            Screen(CameraUiState(count = 3, thumbnail = thumbnail, hint = FrameHint.SMALL_TEXT))
        }

        compose
            .onNodeWithText("Biraz yaklaş, yazı küçük kalıyor")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        compose.onNodeWithText("3 soru çekildi").assertIsDisplayed()
        compose.onNodeWithContentDescription("Fotoğraf çek").assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun everyHintHasItsOwnText() {
        var hint by mutableStateOf(FrameHint.DARK)
        compose.setContent { YanlisDefteriTheme { Screen(CameraUiState(hint = hint)) } }
        val texts =
            mapOf(
                FrameHint.DARK to "Işık az, aydınlık bir yere geç",
                FrameHint.GLARE to "Parlama var, açıyı değiştir",
                FrameHint.SMALL_TEXT to "Biraz yaklaş, yazı küçük kalıyor",
                FrameHint.TILTED to "Telefonu düz tut",
                FrameHint.NO_TEXT to "Yazı görünmüyor, soruyu ortala",
                FrameHint.READY to "Hazır, çekebilirsin",
            )

        texts.forEach { (value, text) ->
            compose.runOnUiThread { hint = value }
            compose.onNodeWithText(text).assertIsDisplayed()
        }
    }

    @Test
    fun deniedPermissionOffersToAllow() {
        var requests = 0
        capture("camera-permission") {
            Screen(permission = PermissionState.DENIED, actions = CameraActions(requestPermission = { requests++ }))
        }

        compose.onNodeWithText("Sorularının fotoğrafını çekmek için kamera izni gerekiyor.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Fotoğraf çek").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Flaş").assertDoesNotExist()
        compose.onNodeWithText("Ayarları aç").assertDoesNotExist()
        compose.onNodeWithText("İzin ver").performClick()
        assertEquals(1, requests)
    }

    @Test
    fun blockedPermissionOpensSettings() {
        var opened = 0
        capture("camera-blocked") {
            Screen(permission = PermissionState.BLOCKED, actions = CameraActions(openSettings = { opened++ }))
        }

        compose.onNodeWithText("İzin ver").assertDoesNotExist()
        compose.onNodeWithText("Ayarları aç").performClick()
        assertEquals(1, opened)
    }

    @Test
    fun missingCameraIsExplained() {
        capture("camera-error") { Screen(status = CameraStatus.Failed(CameraError.MISSING)) }

        compose.onNodeWithText("Bu cihazda kamera bulunamadı. Fotoğrafı galeriden ekle.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Fotoğraf çek").assertIsNotEnabled()
    }

    @Test
    fun addErrorShowsRetryOverThePreview() {
        capture("camera-add-failed") {
            Screen(CameraUiState(count = 1, hint = FrameHint.READY, error = CaptureError.STORAGE, canRetry = true))
        }

        compose.onNodeWithText("Fotoğraf kaydedilemedi. Telefonda yer açıp yeniden dene.").assertIsDisplayed()
        compose.onNodeWithText("Yeniden dene").assertIsDisplayed()
    }

    @Test
    fun discardDialogOffersRetryAndClose() {
        val events = mutableListOf<String>()
        val actions = CameraActions(retry = { events += "retry" }, closeAnyway = { events += "discard" })
        capture("camera-discard") { Screen(CameraUiState(count = 2, exitWarningCount = 2), actions = actions) }

        compose.onNodeWithText("2 fotoğraf eklenemedi. Fotoğraflar telefonda durur, sonra yeniden denenir.").assertIsDisplayed()
        compose.onNodeWithText("Yeniden dene").performClick()
        compose.onNodeWithText("Yine de kapat").performClick()
        assertEquals(listOf("retry", "discard"), events)
    }

    @Test
    fun largeFontKeepsEveryControlVisible() {
        capture("camera-large-font") {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.5f)) {
                Screen(CameraUiState(count = 12, hint = FrameHint.SMALL_TEXT))
            }
        }

        compose.onNodeWithText("12 soru çekildi").assertIsDisplayed()
        compose.onNodeWithText("Bitti").assertIsDisplayed()
        compose.onNodeWithContentDescription("Fotoğraf çek").assertIsDisplayed()
    }
}
