package com.yanlisdefteri.app.ui.navigation

import android.Manifest
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.ui.camera.rememberCameraPermission
import com.yanlisdefteri.data.db.PhotoSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

private const val HOME = "HomeRoute"
private const val QUEUE = "QueueRoute"
private const val RESULTS = "ResultsRoute"
private const val CAMERA = "CameraRoute"

// Küçük görsel gerçek IO'da üretilir ve ekleme onu bekler; waitForIdle bu işi görmez.
private const val IO_WAIT_MS = 5_000L

/** Çekim ekranı düğmeleri, gerçek gezinme grafiğinde. */
@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions") // Her liste kodu ve ekran durumu ayrı test ister.
class CaptureButtonsE2eTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val graph by lazy { CaptureGraphHarness(compose) }

    private fun shutter() = compose.onNodeWithContentDescription("Fotoğraf çek")

    private fun close() = compose.onNodeWithContentDescription("Kapat")

    private fun openCamera() {
        graph.show()
        graph.go(ResultsRoute)
        graph.go(CameraRoute())
    }

    // IO'dan ana döngüye dönen devam ancak koşulda boşta beklenince çalışır.
    private fun awaitAdds(count: Int) = compose.waitUntil(IO_WAIT_MS) { compose.runOnIdle { graph.intake.calls.size == count } }

    private fun awaitFailure() =
        compose.waitUntil(IO_WAIT_MS) { compose.onAllNodesWithText("Yeniden dene").fetchSemanticsNodes().isNotEmpty() }

    private fun press(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    /** İzin ekrandan gerçek sistem akışıyla sorulur. */
    private fun openWithoutPermission(deny: Boolean): CaptureGraphHarness {
        val harness = CaptureGraphHarness(compose, cameraPermission = { rememberCameraPermission() })
        harness.system.denyPermissions = deny
        harness.show()
        harness.go(CameraRoute())
        return harness
    }

    private fun failOneShot() {
        graph.intake.failure = IOException("disk")
        openCamera()
        shutter().performClick()
        awaitFailure()
    }

    @Test
    @Covers("CEK-01")
    fun closeReturnsToThePreviousScreenAndKeepsTheShots() {
        openCamera()
        shutter().performClick()

        close().performClick()
        awaitAdds(1)
        compose.waitForIdle()

        assertEquals(listOf(HOME, RESULTS), graph.stack())
        assertEquals(listOf("foto-1"), graph.intake.calls.map { it.bytes })
    }

    @Test
    @Covers("CEK-03")
    fun eachShotIsQueuedCountedAndTheCameraStaysOpen() {
        openCamera()

        shutter().performClick()
        compose.onNodeWithText("1 soru çekildi").assertExists()
        shutter().performClick()
        compose.onNodeWithText("2 soru çekildi").assertExists()
        awaitAdds(2)

        assertEquals(listOf(HOME, RESULTS, CAMERA), graph.stack())
        assertEquals(listOf("foto-1", "foto-2"), graph.intake.calls.map { it.bytes })
        assertTrue(graph.intake.calls.all { it.source == PhotoSource.CAMERA })
    }

    @Test
    @Covers("CEK-04")
    fun doneOpensTheQueueAfterAShotAndOnlyGoesBackWithout() {
        openCamera()
        press("Bitti")
        assertEquals(listOf(HOME, RESULTS), graph.stack())

        graph.go(CameraRoute())
        shutter().performClick()
        press("Bitti")

        assertEquals(listOf(HOME, RESULTS, QUEUE), graph.stack())
    }

    @Test
    @Covers("CEK-05")
    fun permanentDenialOpensTheAppSettings() {
        val harness = openWithoutPermission(deny = true)
        compose.onNodeWithText("İzin ver").assertDoesNotExist()

        press("Ayarları aç")

        val intent = harness.system.started.single()
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent.action)
        assertEquals("package:${compose.activity.packageName}", intent.dataString)
    }

    @Test
    @Covers("CEK-06")
    fun allowAsksForTheCameraPermission() {
        val harness = openWithoutPermission(deny = false)
        val before = harness.system.launches.size

        press("İzin ver")

        assertEquals(before + 1, harness.system.launches.size)
        assertEquals(Manifest.permission.CAMERA, harness.system.launches.last().input)
    }

    @Test
    @Covers("CEK-07")
    fun retryAddsTheFailedPhotoAgainFromTheBannerAndTheExitQuestion() {
        failOneShot()
        graph.intake.failure = null
        press("Yeniden dene")
        awaitAdds(2)
        assertEquals(listOf("foto-1", "foto-1"), graph.intake.calls.map { it.bytes })

        graph.intake.failure = IOException("disk")
        shutter().performClick()
        awaitAdds(3)
        awaitFailure()
        close().performClick()
        graph.intake.failure = null
        compose.onNode(hasText("Yeniden dene") and hasAnyAncestor(isDialog())).performClick()
        awaitAdds(4)
        compose.waitForIdle()

        assertEquals(listOf("foto-1", "foto-1", "foto-2", "foto-2"), graph.intake.calls.map { it.bytes })
        assertEquals(listOf(HOME, RESULTS, CAMERA), graph.stack())
        compose.onNodeWithText("Yine de kapat").assertDoesNotExist()
    }

    @Test
    @Covers("CEK-08")
    fun closeAnywayLeavesTheFailedPhotoAndReturns() {
        failOneShot()
        close().performClick()

        press("Yine de kapat")

        assertEquals(listOf(HOME, RESULTS), graph.stack())
        assertEquals(1, graph.intake.calls.size)
    }
}
