package com.yanlisdefteri.app.ui.home

import com.yanlisdefteri.app.testing.FakeHomeSource
import com.yanlisdefteri.app.testing.emptySummary
import com.yanlisdefteri.app.testing.fullSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.collect(viewModel: HomeViewModel) = viewModel.state.launchIn(backgroundScope)

    @Test
    fun startsLoadingUntilFirstSummary() =
        runTest(dispatcher) {
            val silent =
                object : HomeSource {
                    override val summary: Flow<HomeSummary> = flow {}
                }
            val viewModel = HomeViewModel(silent)
            collect(viewModel)

            assertEquals(HomeUiState.Loading, viewModel.state.value)
        }

    @Test
    fun followsSourceUpdates() =
        runTest(dispatcher) {
            val source = FakeHomeSource(emptySummary)
            val viewModel = HomeViewModel(source)
            collect(viewModel)
            assertEquals(HomeUiState.Ready(emptySummary), viewModel.state.value)

            source.summary.value = fullSummary

            assertEquals(HomeUiState.Ready(fullSummary), viewModel.state.value)
        }

    @Test
    fun failureShowsErrorAndRetryReadsAgain() =
        runTest(dispatcher) {
            var reads = 0
            val flaky =
                object : HomeSource {
                    override val summary =
                        flow {
                            if (reads++ == 0) throw IOException("okunamadı")
                            emit(fullSummary)
                        }
                }
            val viewModel = HomeViewModel(flaky)
            collect(viewModel)
            assertEquals(HomeUiState.Error, viewModel.state.value)

            viewModel.retry()

            assertEquals(HomeUiState.Ready(fullSummary), viewModel.state.value)
        }
}
