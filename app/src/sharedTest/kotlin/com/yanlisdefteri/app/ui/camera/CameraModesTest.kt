package com.yanlisdefteri.app.ui.camera

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.FakeIntake
import com.yanlisdefteri.app.ui.navigation.CameraRoute
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Tek çekim, yeniden çekim ve hata akışları. */
@RunWith(AndroidJUnit4::class)
class CameraModesTest {
    @get:Rule
    val compose = createComposeRule()

    private val intake = FakeIntake()
    private val camera = FakeCamera()
    private var finished = 0
    private var capturedPath: String? = null

    private fun show(viewModel: CameraViewModel) {
        compose.setContent {
            YanlisDefteriTheme {
                CameraScreen(
                    viewModel = viewModel,
                    onClose = {},
                    onFinished = { finished++ },
                    onCaptured = { capturedPath = it },
                    camera = camera,
                    permission = CameraPermission(PermissionState.GRANTED, {}, {}),
                )
            }
        }
    }

    private fun shutter() = compose.onNodeWithContentDescription("Fotoğraf çek")

    @Test
    fun singleShotHandsOverThePathWithoutQueueing() {
        show(cameraViewModel(intake, CameraRoute(singleShot = true)))
        compose.onNodeWithText("Çözümü çek").assertIsDisplayed()
        compose.onNodeWithText("Bitti").assertDoesNotExist()
        compose.onNodeWithText("soru çekildi", substring = true).assertDoesNotExist()

        shutter().performClick()
        compose.waitForIdle()

        assertEquals("foto-1", File(requireNotNull(capturedPath)).readText())
        assertTrue(intake.calls.isEmpty())
        shutter().assertIsNotEnabled()
    }

    @Test
    fun retakeReplacesTheOldPhotoAndFinishes() {
        show(cameraViewModel(intake, CameraRoute(retakePhotoId = "7")))
        compose.onNodeWithText("Yeniden çek").assertIsDisplayed()
        compose.onNodeWithText("Bitti").assertDoesNotExist()

        shutter().performClick()
        compose.waitForIdle()

        assertEquals(listOf<String?>("7"), intake.calls.map { it.replacesPhotoId })
        assertEquals(1, finished)
    }

    @Test
    fun failedAddKeepsTheFileAndRetries() {
        intake.failure = IllegalStateException("db")
        show(cameraViewModel(intake))

        shutter().performClick()
        compose.onNodeWithText("Fotoğraf sıraya eklenemedi. Yeniden dene.").assertIsDisplayed()
        assertTrue(intake.calls.single().file.exists())

        intake.failure = null
        compose.onNodeWithText("Yeniden dene").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Yeniden dene").assertDoesNotExist()
        assertEquals(2, intake.calls.size)
        assertTrue(intake.calls.none { it.file.exists() })
        compose.onNodeWithText("1 soru çekildi").assertIsDisplayed()
    }

    @Test
    fun failedCaptureIsReportedWithoutCounting() {
        camera.failShots = true
        show(cameraViewModel(intake))

        shutter().performClick()

        compose.onNodeWithText("Fotoğraf çekilemedi. Yeniden çek.").assertIsDisplayed()
        compose.onNodeWithText("0 soru çekildi").assertIsDisplayed()
        compose.onNodeWithText("Yeniden dene").assertDoesNotExist()
        shutter().assertIsEnabled()
    }
}
