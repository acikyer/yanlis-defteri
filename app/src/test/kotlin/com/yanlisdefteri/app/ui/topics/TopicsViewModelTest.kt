package com.yanlisdefteri.app.ui.topics

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.core.curriculum.Curriculum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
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
import org.junit.runner.RunWith
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class TopicsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val flow = MutableStateFlow(fixtureEntries)
    private val curriculumFlow = MutableStateFlow(curriculum)

    private fun viewModel() = TopicsViewModel(curriculumFlow, flow, dispatcher)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun startsLoadingThenFollowsTheSource() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            assertEquals(TopicsUiState.Loading, viewModel.state.value)
            val collector = launch { viewModel.state.collect {} }
            advanceUntilIdle()
            assertEquals(content(), viewModel.state.value)

            flow.value = emptyList()
            advanceUntilIdle()

            assertEquals(content(emptyList()), viewModel.state.value)
            collector.cancel()
        }

    @Test
    fun followsTheCurriculumSource() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            val collector = launch { viewModel.state.collect {} }
            advanceUntilIdle()
            val changed = Curriculum(curriculum.version, curriculum.subjects.take(1))

            curriculumFlow.value = changed
            advanceUntilIdle()

            assertEquals(topicsContent(changed, fixtureEntries), viewModel.state.value)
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
            assertEquals(1, curriculumFlow.subscriptionCount.value)
            advanceTimeBy(2)
            runCurrent()

            assertEquals(0, flow.subscriptionCount.value)
            assertEquals(0, curriculumFlow.subscriptionCount.value)
        }

    @Test
    fun readErrorIsShownAndRetryReconnects() =
        runTest(dispatcher) {
            var fail = true
            val source =
                flow {
                    if (fail) throw IOException("okuma")
                    emitAll(flow)
                }
            val viewModel = TopicsViewModel(curriculumFlow, source, dispatcher)
            val collector = launch { viewModel.state.collect {} }
            advanceUntilIdle()
            assertEquals(TopicsUiState.Failed, viewModel.state.value)

            fail = false
            viewModel.retry()
            advanceUntilIdle()

            assertEquals(content(), viewModel.state.value)
            collector.cancel()
        }

    @Test
    fun cancelledCollectionIsNotReportedAsAnError() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            val first = launch { viewModel.state.collect {} }
            advanceUntilIdle()
            first.cancel()
            advanceTimeBy(6_000)
            assertEquals(content(), viewModel.state.value)

            val seen = mutableListOf<TopicsUiState>()
            val second = launch { viewModel.state.collect { seen.add(it) } }
            advanceUntilIdle()

            assertEquals(listOf(content()), seen)
            second.cancel()
        }
}
