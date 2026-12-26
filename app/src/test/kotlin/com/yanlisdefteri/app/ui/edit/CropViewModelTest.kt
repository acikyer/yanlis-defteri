package com.yanlisdefteri.app.ui.edit

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class CropViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val gateway = FakeEditGateway()
    private val saved = SavedStateHandle()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun CropViewModel.ready() = state.value as CropUiState.Ready

    private fun model() = CropViewModel(gateway, 7, null, saved)

    @Test
    fun unsavedFramesSurviveRecreation() =
        runTest(dispatcher) {
            val first = model()
            advanceUntilIdle()
            first.onEvent(CropEvent.Edit(CropDraft::add))

            val second = model()
            advanceUntilIdle()

            assertEquals(first.ready().draft, second.ready().draft)
            assertTrue(second.ready().dirty)
        }

    @Test
    fun secondSplitWhileSavingIsIgnored() =
        runTest(dispatcher) {
            val model = model()
            advanceUntilIdle()

            model.onEvent(CropEvent.Split)
            model.onEvent(CropEvent.Split)
            model.onEvent(CropEvent.Edit(CropDraft::delete))
            advanceUntilIdle()

            assertEquals(listOf(THREE_FRAMES), gateway.splits)
            assertEquals(
                3,
                model
                    .ready()
                    .draft.frames.size,
            )
        }

    @Test
    fun loadFailureRetries() =
        runTest(dispatcher) {
            gateway.failLoad = true
            val model = model()
            advanceUntilIdle()
            assertEquals(CropUiState.Failed, model.state.value)

            gateway.failLoad = false
            model.onEvent(CropEvent.Retry)
            advanceUntilIdle()

            assertEquals(
                3,
                model
                    .ready()
                    .draft.frames.size,
            )
        }

    @Test
    fun splitCannotRepeatAndReturningReloadsNewIds() =
        runTest(dispatcher) {
            val model = model()
            advanceUntilIdle()
            model.onEvent(CropEvent.Split)
            advanceUntilIdle()
            model.consumeDone()

            model.onEvent(CropEvent.Edit(CropDraft::add))
            model.onEvent(CropEvent.Split)
            model.onEvent(CropEvent.ConfirmDelete)
            advanceUntilIdle()
            assertEquals(1, gateway.splits.size)
            assertFalse(model.ready().dirty)
            assertNull(saved.get<String>("edit_crop_draft"))

            val saved3 = THREE_FRAMES.mapIndexed { index, frame -> frame.copy(questionId = index + 10L) }
            gateway.cropSource = CropSource(pageImage(), saved3)
            model.onResume()
            advanceUntilIdle()
            model.onEvent(CropEvent.Split)
            advanceUntilIdle()

            assertEquals(saved3, gateway.splits.last())
        }

    @Test
    fun photoWithoutFramesIsNotDirtyUntilChanged() =
        runTest(dispatcher) {
            gateway.cropSource = CropSource(pageImage(), emptyList())
            val model = model()
            advanceUntilIdle()
            assertFalse(model.ready().dirty)

            model.onEvent(CropEvent.Edit { it.change(it.selected) { box -> box.moved(0.02f, 0f) } })

            assertTrue(model.ready().dirty)
        }

    @Test
    fun dragIsStoredOnlyWhenReleased() =
        runTest(dispatcher) {
            val model = model()
            advanceUntilIdle()
            model.onEvent(CropEvent.Edit { it.select(it.selected) })
            val before = saved.get<String>("edit_crop_draft")

            model.onEvent(CropEvent.Edit { it.startDrag(it.selected) })
            model.onEvent(CropEvent.Edit { draft -> draft.drag { it.moved(0.02f, 0.01f) } })
            assertEquals(before, saved.get<String>("edit_crop_draft"))
            model.onEvent(CropEvent.Edit(CropDraft::endDrag))

            assertNotEquals(before, saved.get<String>("edit_crop_draft"))
        }
}
