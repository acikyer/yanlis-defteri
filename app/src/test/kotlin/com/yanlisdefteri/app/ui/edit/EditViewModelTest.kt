package com.yanlisdefteri.app.ui.edit

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class EditViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val gateway = FakeEditGateway()
    private val saved = SavedStateHandle()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun EditViewModel.ready() = state.value as EditUiState.Ready

    private fun model() = EditViewModel(gateway, 3, saved)

    @Test
    fun lateOldPreviewNeverOverwritesNewOne() =
        runTest(dispatcher) {
            val model = model()
            advanceUntilIdle()
            val slow = CompletableDeferred<Unit>()
            gateway.previewGate = slow
            model.onEvent(EditEvent.Rotate)
            runCurrent()
            gateway.previewGate = null
            model.onEvent(EditEvent.Rotate)
            advanceUntilIdle()
            assertEquals(322, model.ready().preview?.dpi)

            slow.complete(Unit)
            advanceUntilIdle()

            assertEquals(322, model.ready().preview?.dpi)
            assertFalse(model.ready().rendering)
        }

    @Test
    fun sliderMovesRenderOnceAfterPause() =
        runTest(dispatcher) {
            val model = model()
            advanceUntilIdle()

            listOf(10f, 20f, 30f).forEach { model.onEvent(EditEvent.SetValue(it)) }
            runCurrent()
            assertTrue(model.ready().rendering)
            assertEquals(320, model.ready().preview?.dpi)
            advanceUntilIdle()

            assertEquals(listOf(AUTOMATIC, AUTOMATIC.copy(shadow = 30)), gateway.previews)
        }

    @Test
    fun unsavedSettingsSurviveRecreation() =
        runTest(dispatcher) {
            val first = model()
            advanceUntilIdle()
            first.onEvent(EditEvent.SelectTool(EditTool.SHARPNESS))
            first.onEvent(EditEvent.SetValue(55f))
            advanceUntilIdle()

            val second = model()
            advanceUntilIdle()

            assertEquals(AUTOMATIC.copy(sharpness = 55), second.ready().settings)
            assertEquals(EditTool.SHARPNESS, second.ready().tool)
            assertTrue(second.ready().dirty)
        }

    @Test
    fun secondSaveWhileSavingIsIgnored() =
        runTest(dispatcher) {
            val model = model()
            advanceUntilIdle()

            model.onEvent(EditEvent.Save)
            model.onEvent(EditEvent.Save)
            advanceUntilIdle()

            assertEquals(1, gateway.applied.size)
            assertTrue(model.ready().done)
        }

    @Test
    fun failedPreviewKeepsOldImageAndRetries() =
        runTest(dispatcher) {
            val model = model()
            advanceUntilIdle()
            gateway.failPreview = true
            model.onEvent(EditEvent.Rotate)
            advanceUntilIdle()
            assertTrue(model.ready().previewFailed)
            assertEquals(320, model.ready().preview?.dpi)

            gateway.failPreview = false
            model.onEvent(EditEvent.Retry)
            advanceUntilIdle()

            assertFalse(model.ready().previewFailed)
            assertEquals(322, model.ready().preview?.dpi)
        }

    @Test
    fun returningFromCropAdoptsNewSourceButKeepsUnsavedEdits() =
        runTest(dispatcher) {
            val model = model()
            advanceUntilIdle()
            model.onEvent(EditEvent.Rotate)
            advanceUntilIdle()
            gateway.source = gateway.source?.copy(photoId = 9, settings = EditSettings())

            model.onEvent(EditEvent.Crop)
            model.onResume()
            advanceUntilIdle()

            assertEquals(9L, model.ready().source.photoId)
            assertEquals(1, model.ready().settings.quarterTurns)
        }

    @Test
    fun returningAfterQuestionWasRemovedShowsMissing() =
        runTest(dispatcher) {
            val model = model()
            advanceUntilIdle()
            gateway.source = null

            model.onEvent(EditEvent.Crop)
            model.onResume()
            advanceUntilIdle()

            assertEquals(EditUiState.Missing, model.state.value)
        }
}
