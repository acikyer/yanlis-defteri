package com.yanlisdefteri.app.ui.camera

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.FakeIntake
import com.yanlisdefteri.app.testing.ui.DeadButtonProbe
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import com.yanlisdefteri.app.ui.navigation.CameraRoute
import com.yanlisdefteri.app.ui.setStage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

private const val SHUTTER = "Fotoğraf çek"

/** Çekim ekranının durumları: listede olmayan, küçük ya da sessiz düğme kalmaz. */
@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions") // Her liste kodu ve ekran durumu ayrı test ister.
open class CameraAuditTest {
    @get:Rule
    val compose = createComposeRule()

    private val intake = FakeIntake()

    @Composable
    private fun Stage(
        log: (String) -> Unit,
        permission: PermissionState,
        route: CameraRoute,
    ) {
        val model = remember { cameraViewModel(intake, route) }
        val camera = remember { FakeCamera() }
        CameraScreen(
            viewModel = model,
            onClose = { log("kapandı") },
            onFinished = { log("bitti") },
            onCaptured = { log("teslim") },
            camera = camera,
            permission = CameraPermission(permission, { log("izin") }, { log("ayarlar") }),
        )
    }

    private fun stage(
        permission: PermissionState = PermissionState.GRANTED,
        route: CameraRoute = CameraRoute(),
    ): () -> Unit = compose.setStage { log -> Stage(log, permission, route) }

    private fun tap(description: String) {
        compose.onNodeWithContentDescription(description).performClick()
        compose.waitForIdle()
    }

    private fun audit(vararg expected: String) {
        val result = ScreenAuditor(compose, listOf("Çekim"), expected.toList()).audit()

        assertEquals(expected.sorted(), result.matched.map { it.code }.sorted())
    }

    private fun failedShot(reset: () -> Unit) {
        intake.failure = IOException("disk")
        reset()
        tap(SHUTTER)
    }

    @Test
    fun readyCameraListsOnlyKnownButtons() {
        stage()

        audit("CEK-01", "CEK-02", "CEK-03", "CEK-04")
        tap(SHUTTER)
        audit("CEK-01", "CEK-02", "CEK-03", "CEK-04")
    }

    @Test
    fun singleShotHasNoDoneButton() {
        stage(route = CameraRoute(singleShot = true))

        audit("CEK-01", "CEK-02", "CEK-03")
    }

    @Test
    fun failedPhotoStatesListOnlyKnownButtons() {
        failedShot(stage())
        audit("CEK-01", "CEK-02", "CEK-03", "CEK-04", "CEK-07")

        tap("Kapat")

        audit("CEK-01", "CEK-02", "CEK-03", "CEK-04", "CEK-07", "CEK-08")
    }

    @Test
    fun deniedPermissionListsOnlyKnownButtons() {
        stage(PermissionState.DENIED)

        audit("CEK-01", "CEK-03", "CEK-04", "CEK-06")
    }

    @Test
    fun blockedPermissionListsOnlyKnownButtons() {
        stage(PermissionState.BLOCKED)

        audit("CEK-01", "CEK-03", "CEK-04", "CEK-05")
    }

    @Test
    fun noReadyButtonIsSilent() {
        val pressed = DeadButtonProbe(compose, open = stage()).probe()

        assertEquals(setOf("Kapat", "Flaş", SHUTTER, "Bitti"), pressed.toSet())
    }

    @Test
    fun noButtonWithoutPermissionIsSilent() {
        val pressed = DeadButtonProbe(compose, open = stage(PermissionState.BLOCKED)).probe()

        assertEquals(setOf("Kapat", "Bitti", "Ayarları aç"), pressed.toSet())
    }

    @Test
    fun retryBannerIsNotSilent() {
        val reset = stage()
        val open = {
            failedShot(reset)
            intake.failure = null
        }

        val pressed = DeadButtonProbe(compose, open = open).probe()

        assertEquals(setOf("Kapat", "Flaş", SHUTTER, "Bitti", "Yeniden dene"), pressed.toSet())
    }

    @Test
    fun noButtonInTheExitQuestionIsSilent() {
        val reset = stage()
        val open = {
            failedShot(reset)
            tap("Kapat")
            intake.failure = null
        }
        val behind = "Onay penceresi açıkken arkadaki çıkış düğmesine dokunulamaz"

        val pressed = DeadButtonProbe(compose, open, mapOf("Kapat" to behind, "Bitti" to behind)).probe()

        assertEquals(setOf("Flaş", SHUTTER, "Yeniden dene", "Yine de kapat"), pressed.toSet())
    }
}
