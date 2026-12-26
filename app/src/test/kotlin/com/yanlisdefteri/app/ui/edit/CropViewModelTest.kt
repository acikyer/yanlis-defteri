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
}
