package com.yanlisdefteri.app.ui.camera

import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.capture.IntakeSummary
import com.yanlisdefteri.app.capture.PhotoIntake
import com.yanlisdefteri.app.ui.navigation.CameraRoute
import com.yanlisdefteri.core.model.Subject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException

private class RecordingIntake : PhotoIntake {
    val added = mutableListOf<String>()
    var gate: CompletableDeferred<Unit>? = null
    var failure: Exception? = null
    var unreadable = 0

    override suspend fun add(
        images: List<Uri>,
        subject: Subject?,
        replacesPhotoId: Long?,
    ): IntakeSummary {
        added.add(File(requireNotNull(images.single().path)).readText())
        gate?.await()
        failure?.let { throw it }
        return IntakeSummary(if (unreadable == 0) listOf(1L) else emptyList(), unreadable)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class CameraViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val dispatcher = UnconfinedTestDispatcher()
    private val intake = RecordingIntake()
    private val appScope = CoroutineScope(SupervisorJob() + dispatcher)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(
        route: CameraRoute = CameraRoute(),
        savedState: SavedStateHandle = SavedStateHandle(),
        directory: File = File(folder.root, "capture"),
        thumbnail: suspend (File) -> ImageBitmap? = { null },
    ) = CameraViewModel(savedState, route, intake, appScope, directory, thumbnail, dispatcher)

    private fun CameraViewModel.shoot(content: String): File {
        val file = requireNotNull(startCapture())
        file.writeText(content)
        onPhotoSaved(file)
        return file
    }

    @Test
    fun secondTapWhileCapturingIsIgnored() {
        val viewModel = viewModel()

        assertNotNull(viewModel.startCapture())
        assertNull(viewModel.startCapture())
    }

    @Test
    fun fileNamesAreUniqueInsideTheCaptureFolder() {
        val viewModel = viewModel()

        val first = viewModel.shoot("a")
        val second = viewModel.shoot("b")

        assertNotEquals(first.name, second.name)
        assertEquals("capture", first.parentFile?.name)
    }

    @Test
    fun unusableFolderIsReported() {
        val viewModel = viewModel(directory = File(folder.newFile("dolu"), "capture"))

        assertNull(viewModel.startCapture())
        assertEquals(CaptureError.STORAGE, viewModel.state.value.error)
    }

    @Test
    fun slowAddDoesNotBlockShootingAndKeepsTheOrder() {
        val gate = CompletableDeferred<Unit>()
        intake.gate = gate
        val viewModel = viewModel()

        val first = viewModel.shoot("a")
        val second = viewModel.shoot("b")

        assertEquals(2, viewModel.state.value.count)
        assertEquals(listOf("a"), intake.added)
        gate.complete(Unit)
        assertEquals(listOf("a", "b"), intake.added)
        assertFalse(first.exists() || second.exists())
    }

    @Test
    fun thumbnailIsReadBeforeTheFileIsDeleted() {
        val image = ImageBitmap(1, 1)
        val viewModel = viewModel(thumbnail = { file -> image.takeIf { file.exists() } })

        val file = viewModel.shoot("a")

        assertEquals(image, viewModel.state.value.thumbnail)
        assertFalse(file.exists())
    }

    @Test
    fun slowOlderThumbnailDoesNotReplaceTheNewerOne() {
        val slow = CompletableDeferred<ImageBitmap>()
        val newer = ImageBitmap(2, 2)
        val viewModel = viewModel(thumbnail = { file -> if (file.readText() == "a") slow.await() else newer })

        viewModel.shoot("a")
        viewModel.shoot("b")
        slow.complete(ImageBitmap(1, 1))

        assertEquals(newer, viewModel.state.value.thumbnail)
        assertEquals(listOf("a", "b"), intake.added)
    }

    @Test
    fun counterAndTorchSurviveProcessDeath() {
        val savedState = SavedStateHandle()
        viewModel(savedState = savedState).apply {
            shoot("a")
            toggleTorch()
        }

        val restored = viewModel(savedState = savedState).state.value

        assertEquals(1, restored.count)
        assertTrue(restored.torchOn)
    }

    @Test
    fun storageFailureKeepsTheFileUntilRetrySucceeds() {
        intake.failure = IOException("disk")
        val viewModel = viewModel()
        val file = viewModel.shoot("a")

        assertEquals(CaptureError.STORAGE, viewModel.state.value.error)
        assertTrue(viewModel.state.value.canRetry)
        assertTrue(file.exists())

        intake.failure = null
        viewModel.retry()

        assertNull(viewModel.state.value.error)
        assertFalse(viewModel.state.value.canRetry)
        assertFalse(file.exists())
    }

    @Test
    fun laterSuccessDoesNotHideAnEarlierFailure() {
        intake.failure = IOException("disk")
        val viewModel = viewModel()
        val first = viewModel.shoot("a")
        intake.failure = null

        viewModel.shoot("b")

        assertTrue(viewModel.state.value.canRetry)
        assertEquals(CaptureError.STORAGE, viewModel.state.value.error)
        assertTrue(first.exists())
    }

    @Test
    fun unreadablePhotoCountsAsFailure() {
        intake.unreadable = 1
        val viewModel = viewModel()

        val file = viewModel.shoot("a")

        assertEquals(CaptureError.UNREADABLE, viewModel.state.value.error)
        assertTrue(file.exists())
    }

    @Test
    fun retakeFailureUnlocksAndANewShotDropsTheOldFile() {
        intake.failure = IllegalStateException("db")
        val viewModel = viewModel(CameraRoute(retakePhotoId = 3))
        val old = viewModel.shoot("a")
        assertFalse(viewModel.state.value.locked)

        intake.failure = null
        viewModel.shoot("b")

        assertFalse(old.exists())
        assertEquals(CameraOutcome.Finished, viewModel.state.value.outcome)
        viewModel.onOutcomeHandled()
        assertNull(viewModel.state.value.outcome)
    }

    @Test
    fun failedCaptureRemovesThePartialFile() {
        val viewModel = viewModel()
        val file = requireNotNull(viewModel.startCapture())
        file.writeText("yarım")

        viewModel.onCaptureFailed(file)

        assertFalse(file.exists())
        assertFalse(viewModel.state.value.capturing)
        assertEquals(0, viewModel.state.value.count)
    }
}
