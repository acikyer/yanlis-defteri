package com.yanlisdefteri.app.ui.camera

import android.os.SystemClock
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.camera.FrameHint
import com.yanlisdefteri.app.testing.FakeIntake
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.app.testing.Covers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CameraScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val intake = FakeIntake()
    private val camera = FakeCamera()
    private var closed = 0
    private var finished = 0

    private fun show(
        viewModel: CameraViewModel,
        device: CameraDevice = camera,
    ) {
        compose.setContent {
            YanlisDefteriTheme {
                CameraScreen(
                    viewModel = viewModel,
                    onClose = { closed++ },
                    onFinished = { finished++ },
                    onCaptured = {},
                    camera = device,
                    permission = CameraPermission(PermissionState.GRANTED, {}, {}),
                )
            }
        }
    }

    private fun shutter() = compose.onNodeWithContentDescription("Fotoğraf çek")

    private fun flash() = compose.onNodeWithContentDescription("Flaş")

    @Test
    fun eachShotRaisesTheCounterAndSendsTheFileInOrder() {
        show(cameraViewModel(intake))
        compose.onNodeWithText("Soru çek").assertIsDisplayed()
        compose.onNodeWithText("0 soru çekildi").assertIsDisplayed()

        shutter().performClick()
        compose.onNodeWithText("1 soru çekildi").assertIsDisplayed()
        shutter().assertIsEnabled().performClick()
        compose.onNodeWithText("2 soru çekildi").assertIsDisplayed()

        compose.waitForIdle()
        assertEquals(listOf("foto-1", "foto-2"), intake.calls.map { it.bytes })
        assertTrue(intake.calls.none { it.file.exists() })
    }

    @Test
    fun onlyTheShutterIsDisabledWhileCapturing() {
        camera.holdShots = true
        show(cameraViewModel(intake))

        shutter().performClick()
        shutter().assertIsNotEnabled().performClick()
        compose.onNodeWithText("Bitti").assertIsEnabled()

        compose.runOnUiThread { camera.finishShot() }
        compose.onNodeWithText("1 soru çekildi").assertIsDisplayed()
        shutter().assertIsEnabled()
        assertEquals(1, camera.shots)
    }

    @Test
    fun doneClosesWithoutShotsAndFinishesAfterOne() {
        show(cameraViewModel(intake))
        compose.onNodeWithText("Bitti").performClick()
        compose.waitForIdle()
        assertEquals(1, closed)
        assertEquals(0, finished)

        shutter().performClick()
        compose.onNodeWithText("Bitti").performClick()
        compose.waitForIdle()
        assertEquals(1, finished)
        compose.onNodeWithContentDescription("Kapat").performClick()
        compose.waitForIdle()
        assertEquals(2, closed)
        assertEquals(1, finished)
    }

    @Test
    @Covers("CEK-02")
    fun flashTogglesAndReadsItsState() {
        show(cameraViewModel(intake))
        flash().assertIsOff().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Kapalı"))

        flash().performClick()

        flash().assertIsOn().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Açık"))
        compose.waitForIdle()
        assertTrue(camera.torch)
        flash().performClick()
        flash().assertIsOff()
    }

    @Test
    fun flashIsHiddenWithoutAFlashUnit() {
        show(cameraViewModel(intake), FakeCamera(CameraStatus.Ready(hasFlash = false)))

        flash().assertDoesNotExist()
        shutter().assertIsEnabled()
    }

    @Test
    fun cameraProblemsAreExplainedAndShutterStaysDisabled() {
        show(cameraViewModel(intake), FakeCamera(CameraStatus.Failed(CameraError.IN_USE)))

        compose.onNodeWithText("Kamera başka bir uygulamada açık. O uygulamayı kapatıp yeniden dene.").assertIsDisplayed()
        shutter().assertIsNotEnabled()
        flash().assertDoesNotExist()
    }

    @Test
    fun steadyFrameReportShowsItsHint() {
        show(cameraViewModel(intake))
        compose.waitForIdle()

        compose.runOnUiThread { camera.frameSink(sampleReport.copy(hint = FrameHint.DARK)) }
        SystemClock.sleep(600)
        compose.runOnUiThread { camera.frameSink(sampleReport.copy(hint = FrameHint.DARK)) }

        compose.onNodeWithText("Işık az, aydınlık bir yere geç").assertIsDisplayed()
        shutter().assertIsEnabled()
    }
}
