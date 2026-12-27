package com.yanlisdefteri.app.ui.camera

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.FakeIntake
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val WARNING = "1 fotoğraf eklenemedi. Fotoğraflar telefonda durur, sonra yeniden denenir."

/** Çekim sürerken ve eklenemeyen fotoğraf varken ekrandan çıkış. */
@RunWith(AndroidJUnit4::class)
class CameraExitTest {
    @get:Rule
    val compose = createComposeRule()

    private val intake = FakeIntake()
    private val camera = FakeCamera()
    private var closed = 0
    private var finished = 0

    private fun show() {
        val viewModel = cameraViewModel(intake)
        compose.setContent {
            YanlisDefteriTheme {
                CameraScreen(
                    viewModel = viewModel,
                    onClose = { closed++ },
                    onFinished = { finished++ },
                    onCaptured = {},
                    camera = camera,
                    permission = CameraPermission(PermissionState.GRANTED, {}, {}),
                )
            }
        }
    }

    private fun shutter() = compose.onNodeWithContentDescription("Fotoğraf çek")

    @Test
    fun closeAndDoneWaitForTheShotInProgress() {
        camera.holdShots = true
        show()

        shutter().performClick()
        compose.onNodeWithContentDescription("Kapat").performClick()
        compose.onNodeWithText("Bitti").performClick()
        compose.waitForIdle()
        assertEquals(0, closed + finished)

        compose.runOnUiThread { camera.finishShot() }
        compose.waitForIdle()

        assertEquals(1, finished)
        assertEquals(0, closed)
        assertEquals("foto-1", intake.calls.single().bytes)
    }

    @Test
    fun closingWithAFailedPhotoAsksFirst() {
        intake.failure = IllegalStateException("db")
        show()
        shutter().performClick()

        compose.onNodeWithContentDescription("Kapat").performClick()

        compose.onNodeWithText(WARNING).assertIsDisplayed()
        assertEquals(0, closed)
        compose.onNodeWithText("Yine de kapat").performClick()
        compose.waitForIdle()
        assertEquals(1, closed)
        assertTrue(intake.calls.single().file.exists())
        compose.onNodeWithText(WARNING).assertDoesNotExist()
    }
}
