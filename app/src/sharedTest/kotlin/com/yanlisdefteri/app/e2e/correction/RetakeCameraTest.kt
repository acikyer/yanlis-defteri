@file:Suppress("InvalidPackageDeclaration", "ktlint:standard:package-name")

package com.yanlisdefteri.app.flow.correction

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.camera.FrameReport
import com.yanlisdefteri.app.flow.see
import com.yanlisdefteri.app.flow.tap
import com.yanlisdefteri.app.flow.tapDescription
import com.yanlisdefteri.app.flow.waitUntil
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.samples.SamplePage
import com.yanlisdefteri.app.ui.camera.CameraDevice
import com.yanlisdefteri.app.ui.camera.CameraPermission
import com.yanlisdefteri.app.ui.camera.CameraStatus
import com.yanlisdefteri.app.ui.camera.PermissionState
import com.yanlisdefteri.app.ui.navigation.CaptureDependencies
import com.yanlisdefteri.app.ui.navigation.HomeRoute
import com.yanlisdefteri.app.ui.navigation.ResultsRoute
import com.yanlisdefteri.app.ui.navigation.captureGraph
import com.yanlisdefteri.app.ui.navigation.correctionGraph
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Deklanşöre basınca hazır örnek sayfayı yazan kamera. */
private class SheetCamera(
    private val page: File,
) : CameraDevice {
    @Composable
    override fun Preview(
        torchOn: Boolean,
        onStatus: (CameraStatus) -> Unit,
        onFrame: (FrameReport) -> Unit,
        modifier: Modifier,
    ) {
        LaunchedEffect(Unit) { onStatus(CameraStatus.Ready(hasFlash = false)) }
        Box(modifier)
    }

    override fun takePhoto(
        target: File,
        onResult: (saved: Boolean) -> Unit,
    ) {
        page.copyTo(target, overwrite = true)
        onResult(true)
    }
}

@RunWith(AndroidJUnit4::class)
class RetakeCameraTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val flow by lazy { CorrectionFlow(compose) }
    private var scenario: ActivityScenario<ComponentActivity>? = null

    @Before
    fun setUp() = flow.setUp()

    @After
    fun tearDown() {
        scenario?.close()
        flow.tearDown()
    }

    /** Gerçek bağımlılıklar; yalnız kamera ve izni sahtedir. */
    private fun capture(camera: CameraDevice): CaptureDependencies {
        val real = flow.robot.application.container.capture
        return CaptureDependencies(
            intake = real.intake,
            queue = real.queue,
            inbox = real.inbox,
            connectivity = real.connectivity,
            notifications = real.notifications,
            gallery = real.gallery,
            sharpness = real.sharpness,
            pdfReader = real.pdfReader,
            pdfExporter = real.pdfExporter,
            outbox = real.outbox,
            singleShotDir = real.singleShotDir,
            loadThumbnail = real.loadThumbnail,
            appScope = real.appScope,
            clock = real.clock,
            cameraDevice = { camera },
            cameraPermission = { CameraPermission(PermissionState.GRANTED, {}, {}) },
        )
    }

    private fun showResults(capture: CaptureDependencies) {
        val correction = flow.robot.application.container.correction
        scenario = ActivityScenario.launch(ComponentActivity::class.java)
        scenario?.onActivity { activity ->
            activity.setContent {
                YanlisDefteriTheme {
                    val navController = rememberNavController()
                    NavHost(navController, startDestination = HomeRoute) {
                        composable<HomeRoute> {
                            Text("ana ekran")
                            LaunchedEffect(Unit) { navController.navigate(ResultsRoute) }
                        }
                        correctionGraph(navController, correction)
                        captureGraph(navController, capture, {}, {})
                    }
                }
            }
        }
    }

    @Test
    @Covers("SON-04")
    fun theNewShotTakesThePlaceOfTheRejectedPhoto() {
        val oldId = flow.seed(flow.unreadablyBlurred()).single()
        val oldFile = flow.originalFile(oldId)
        showResults(capture(SheetCamera(flow.sample(SamplePage.CLEAN))))
        val robot = flow.robot
        robot.see("Fotoğraf bulanık")

        robot.tap("Yeniden çek")
        robot.tapDescription("Fotoğraf çek")

        robot.see("1 soru hazır")
        robot.waitUntil { flow.problems().isEmpty() && !oldFile.exists() }
        assertNotEquals(oldId, flow.drafts().single().photoId)
        assertEquals(1, flow.drafts().size)
    }
}
