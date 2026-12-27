package com.yanlisdefteri.app.ui.camera

import android.Manifest
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yanlisdefteri.app.capture.CaptureOutbox
import com.yanlisdefteri.app.capture.IntakeSummary
import com.yanlisdefteri.app.capture.PhotoIntake
import com.yanlisdefteri.app.ui.navigation.CameraRoute
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.PhotoSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

private const val TIMEOUT_MILLIS = 30_000L

/** Gerçek CameraX ile çekim; emülatörde arka kamera virtualscene'dir. */
@RunWith(AndroidJUnit4::class)
class CameraDeviceTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val received = mutableListOf<ByteArray>()
    private var capturedPath: String? = null

    private val intake =
        object : PhotoIntake {
            override suspend fun add(
                images: List<Uri>,
                source: PhotoSource,
                subject: Subject?,
                replacesPhotoId: String?,
                requestKey: String?,
            ): IntakeSummary {
                received.add(File(requireNotNull(images.single().path)).readBytes())
                return IntakeSummary(listOf("photo-1"), 0)
            }
        }

    @Before
    fun grantCamera() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.uiAutomation.grantRuntimePermission(instrumentation.targetContext.packageName, Manifest.permission.CAMERA)
    }

    private fun openAndShoot(route: CameraRoute) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        val root = File(context.cacheDir, "device-${UUID.randomUUID()}")
        val viewModel =
            CameraViewModel(
                savedState = SavedStateHandle(),
                route = route,
                outbox = CaptureOutbox(File(root, "queue"), intake, scope),
                appScope = scope,
                singleShotDir = File(root, "single"),
                loadThumbnail = captureThumbnailLoader(context),
            )
        compose.setContent {
            YanlisDefteriTheme {
                CameraScreen(viewModel = viewModel, onClose = {}, onFinished = {}, onCaptured = { capturedPath = it })
            }
        }
        compose.waitUntil(TIMEOUT_MILLIS) {
            compose.onAllNodes(hasContentDescription("Fotoğraf çek") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("Fotoğraf çek").performClick()
    }

    private fun assertJpeg(bytes: ByteArray) {
        assertTrue(bytes.size > 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte())
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        assertTrue(bounds.outWidth > 0 && bounds.outHeight > 0)
    }

    @Test
    fun shotReachesTheIntakeAsAValidJpeg() {
        openAndShoot(CameraRoute())

        compose.waitUntil(TIMEOUT_MILLIS) { received.isNotEmpty() }
        assertJpeg(received.single())
    }

    @Test
    fun singleShotReturnsAValidJpegPath() {
        openAndShoot(CameraRoute(singleShot = true))

        compose.waitUntil(TIMEOUT_MILLIS) { capturedPath != null }
        assertJpeg(File(requireNotNull(capturedPath)).readBytes())
        assertTrue(received.isEmpty())
    }
}
