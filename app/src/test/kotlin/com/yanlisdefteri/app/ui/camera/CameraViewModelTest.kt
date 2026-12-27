package com.yanlisdefteri.app.ui.camera

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.capture.CaptureOutbox
import com.yanlisdefteri.app.testing.FakeIntake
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

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class CameraViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val dispatcher = UnconfinedTestDispatcher()
    private val intake = FakeIntake()
    private val appScope = CoroutineScope(SupervisorJob() + dispatcher)
    private val queueDir by lazy { File(folder.root, "capture/queue") }

    private fun outbox(directory: File = queueDir) = CaptureOutbox(directory, intake, appScope, dispatcher, dispatcher)

    private fun queued(): List<String> =
        queueDir
            .listFiles()
            .orEmpty()
            .sortedBy { it.name }
            .map { it.readText() }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(
        route: CameraRoute = CameraRoute(),
        savedState: SavedStateHandle = SavedStateHandle(),
        outbox: CaptureOutbox = outbox(),
        thumbnail: suspend (File) -> ImageBitmap? = { null },
    ) = CameraViewModel(savedState, route, outbox, appScope, File(folder.root, "capture/single"), thumbnail, dispatcher)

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
        assertEquals("queue", first.parentFile?.name)
    }

    @Test
    fun unusableFolderIsReported() {
        val viewModel = viewModel(outbox = outbox(File(folder.newFile("dolu"), "queue")))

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
        assertEquals(listOf("a"), intake.calls.map { it.bytes })
        gate.complete(Unit)
        assertEquals(listOf("a", "b"), intake.calls.map { it.bytes })
        assertFalse(first.exists() || second.exists())
        assertTrue(queued().isEmpty())
    }

    @Test
    fun thumbnailIsReadBeforeTheFileIsDeleted() {
        val image = ImageBitmap(1, 1)
        val viewModel = viewModel(thumbnail = { file -> image.takeIf { file.exists() } })

        viewModel.shoot("a")

        assertEquals(image, viewModel.state.value.thumbnail)
        assertTrue(queued().isEmpty())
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
        assertEquals(listOf("a", "b"), intake.calls.map { it.bytes })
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
        viewModel.shoot("a")

        assertEquals(CaptureError.STORAGE, viewModel.state.value.error)
        assertTrue(viewModel.state.value.canRetry)
        assertEquals(listOf("a"), queued())

        intake.failure = null
        viewModel.retry()

        assertNull(viewModel.state.value.error)
        assertFalse(viewModel.state.value.canRetry)
        assertTrue(queued().isEmpty())
    }

    @Test
    fun laterSuccessDoesNotHideAnEarlierFailure() {
        intake.failure = IOException("disk")
        val viewModel = viewModel()
        viewModel.shoot("a")
        intake.failure = null

        viewModel.shoot("b")

        assertTrue(viewModel.state.value.canRetry)
        assertEquals(CaptureError.STORAGE, viewModel.state.value.error)
        assertEquals(listOf("a"), queued())
    }

    @Test
    fun unreadablePhotoCountsAsFailure() {
        intake.unreadable = 1
        val viewModel = viewModel()

        viewModel.shoot("a")

        assertEquals(CaptureError.UNREADABLE, viewModel.state.value.error)
        assertEquals(listOf("a"), queued())
    }

    @Test
    fun retakeFailureUnlocksAndANewShotDropsTheOldFile() {
        intake.failure = IllegalStateException("db")
        val viewModel = viewModel(CameraRoute(retakePhotoId = "3"))
        viewModel.shoot("a")
        assertFalse(viewModel.state.value.locked)

        intake.failure = null
        viewModel.shoot("b")

        assertTrue(queued().isEmpty())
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

    @Test
    fun closeWaitsForTheRunningShot() {
        val viewModel = viewModel()
        val file = requireNotNull(viewModel.startCapture())

        viewModel.requestExit(CameraExit.CLOSE)
        assertNull(viewModel.state.value.outcome)
        file.writeText("a")
        viewModel.onPhotoSaved(file)

        assertEquals(CameraOutcome.Closed, viewModel.state.value.outcome)
        assertEquals(listOf("a"), intake.calls.map { it.bytes })
    }

    @Test
    fun doneDuringTheFirstShotFinishesAfterItArrives() {
        val viewModel = viewModel()
        val file = requireNotNull(viewModel.startCapture())

        viewModel.requestExit(CameraExit.DONE)
        file.writeText("a")
        viewModel.onPhotoSaved(file)

        assertEquals(CameraOutcome.Finished, viewModel.state.value.outcome)
    }

    @Test
    fun stuckShotIsAbandonedAfterFiveSeconds() {
        val viewModel = viewModel()
        viewModel.startCapture()

        viewModel.requestExit(CameraExit.CLOSE)
        viewModel.requestExit(CameraExit.CLOSE)
        dispatcher.scheduler.advanceTimeBy(4_999)
        dispatcher.scheduler.runCurrent()
        assertNull(viewModel.state.value.outcome)
        dispatcher.scheduler.advanceTimeBy(2)
        dispatcher.scheduler.runCurrent()

        assertEquals(CameraOutcome.Closed, viewModel.state.value.outcome)
    }

    @Test
    fun closingAnywayKeepsTheFailedFiles() {
        val viewModel = viewModel()
        viewModel.shoot("a")
        intake.failure = IOException("disk")
        viewModel.shoot("b")
        viewModel.shoot("c")

        viewModel.requestExit(CameraExit.DONE)
        assertEquals(2, viewModel.state.value.exitWarningCount)
        assertNull(viewModel.state.value.outcome)
        viewModel.closeAnyway()

        assertEquals(listOf("b", "c"), queued())
        assertEquals(0, viewModel.state.value.exitWarningCount)
        assertEquals(CameraOutcome.Finished, viewModel.state.value.outcome)
    }

    @Test
    fun doneWithOnlyFailedPhotosClosesInsteadOfOpeningTheQueue() {
        intake.failure = IOException("disk")
        val viewModel = viewModel()
        viewModel.shoot("a")

        viewModel.requestExit(CameraExit.DONE)
        viewModel.closeAnyway()

        assertEquals(CameraOutcome.Closed, viewModel.state.value.outcome)
    }

    @Test
    fun retryFromTheDialogKeepsTheCameraOpen() {
        intake.failure = IOException("disk")
        val viewModel = viewModel()
        viewModel.shoot("a")
        viewModel.requestExit(CameraExit.CLOSE)
        intake.failure = null

        viewModel.retry()

        assertEquals(0, viewModel.state.value.exitWarningCount)
        assertNull(viewModel.state.value.outcome)
        assertTrue(queued().isEmpty())
    }

    @Test
    fun openingTheCameraRetriesWhatAnEarlierOneLeft() {
        intake.failure = IOException("disk")
        viewModel().shoot("a")
        intake.failure = null

        val viewModel = viewModel()

        assertEquals(listOf("a", "a"), intake.calls.map { it.bytes })
        assertNull(viewModel.state.value.error)
        assertEquals(0, viewModel.state.value.count)
    }

    @Test
    fun earlierFailureIsShownWhenTheCameraOpens() {
        intake.failure = IOException("disk")
        viewModel().shoot("a")

        val state = viewModel().state.value

        assertEquals(CaptureError.STORAGE to true, state.error to state.canRetry)
    }

    @Test
    fun retakeRetrySucceedingFinishes() {
        intake.failure = IOException("disk")
        val viewModel = viewModel(CameraRoute(retakePhotoId = "3"))
        viewModel.shoot("a")
        intake.failure = null

        viewModel.retry()

        assertEquals(CameraOutcome.Finished, viewModel.state.value.outcome)
    }

    @Test
    fun singleShotStaysOutOfTheQueue() {
        val viewModel = viewModel(CameraRoute(singleShot = true))

        val file = viewModel.shoot("a")
        viewModel().state

        assertEquals("single", file.parentFile?.name)
        assertTrue(file.exists())
        assertTrue(intake.calls.isEmpty())
    }

    @Test
    fun closeDuringARetakeShotStillReplacesThePhoto() {
        val viewModel = viewModel(CameraRoute(retakePhotoId = "3"))
        val file = requireNotNull(viewModel.startCapture())
        viewModel.requestExit(CameraExit.CLOSE)

        file.writeText("a")
        viewModel.onPhotoSaved(file)

        assertEquals(CameraOutcome.Finished, viewModel.state.value.outcome)
        assertEquals("3", intake.calls.single().replacesPhotoId)
    }

    @Test
    fun closeDuringASingleShotStillDeliversTheFrame() {
        val viewModel = viewModel(CameraRoute(singleShot = true))
        val file = requireNotNull(viewModel.startCapture())
        viewModel.requestExit(CameraExit.CLOSE)

        file.writeText("a")
        viewModel.onPhotoSaved(file)

        assertEquals(CameraOutcome.Captured(file.absolutePath), viewModel.state.value.outcome)
    }
}
