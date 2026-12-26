package com.yanlisdefteri.app.ui.topics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TopicsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val flow = MutableStateFlow(fixtureEntries)
    private var loads = 0

    private fun viewModel() =
        TopicsViewModel(
            {
                loads++
                curriculum
            },
            flow,
            dispatcher,
        )

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun startsLoadingThenFollowsTheSource() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            assertEquals(TopicsUiState.Loading, viewModel.state.value)
            assertEquals(0, loads)
            val collector = launch { viewModel.state.collect {} }
            advanceUntilIdle()
            assertEquals(content(), viewModel.state.value)

            flow.value = emptyList()
            advanceUntilIdle()

            assertEquals(content(emptyList()), viewModel.state.value)
            assertEquals(1, loads)
            collector.cancel()
        }

    @Test
    fun stopsCollectingFiveSecondsAfterTheLastSubscriber() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            val collector = launch { viewModel.state.collect {} }
            advanceUntilIdle()
            collector.cancel()

            advanceTimeBy(4_999)
            assertEquals(1, flow.subscriptionCount.value)
            advanceTimeBy(2)
            runCurrent()

            assertEquals(0, flow.subscriptionCount.value)
        }
}
