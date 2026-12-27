package com.yanlisdefteri.app.ui.home

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.FakeHomeSource
import com.yanlisdefteri.app.testing.emptySummary
import com.yanlisdefteri.app.testing.fullSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLog
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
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
                    override suspend fun dismissCorruptDatabase(seenCopy: String) = fail("beklenmeyen çağrı")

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
                    override suspend fun dismissCorruptDatabase(seenCopy: String) = fail("beklenmeyen çağrı")

                    override val summary =
                        flow {
                            if (reads++ == 0) throw IOException("okunamadı")
                            emit(fullSummary)
                        }
                }
            val viewModel = HomeViewModel(flaky)
            collect(viewModel)
            assertEquals(HomeUiState.Error, viewModel.state.value)

            assertTrue(ShadowLog.getLogsForTag("YanlisDefteri").any { it.msg == IOException::class.java.name })

            viewModel.retry()

            assertEquals(HomeUiState.Ready(fullSummary), viewModel.state.value)
        }

    @Test
    fun resubscribingKeepsTheLastSummaryWhileTheSourceIsSlow() =
        runTest {
            val slow =
                object : HomeSource {
                    override suspend fun dismissCorruptDatabase(seenCopy: String) = fail("beklenmeyen çağrı")

                    override val summary =
                        flow {
                            delay(1_000)
                            emit(fullSummary)
                        }
                }
            val viewModel = HomeViewModel(slow)
            val first = backgroundScope.launch { viewModel.state.collect {} }
            advanceTimeBy(2_000)
            first.cancel()
            advanceTimeBy(6_000)

            val seen = mutableListOf<HomeUiState>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect { seen.add(it) } }
            advanceTimeBy(2_000)

            assertEquals(listOf<HomeUiState>(HomeUiState.Ready(fullSummary)), seen)
        }

    @Test
    fun dismissingTheCorruptCopyClearsTheNoticeAndFailureIsShown() =
        runTest(dispatcher) {
            val corrupt = emptySummary.copy(corruptCopy = "db.corrupt-1")
            val source = FakeHomeSource(corrupt)
            val viewModel = HomeViewModel(source)
            collect(viewModel)

            source.dismissError = IOException("silinemedi")
            viewModel.dismissCorruptDatabase("db.corrupt-1")
            assertEquals(HomeUiState.Ready(corrupt, dismissFailed = true), viewModel.state.value)

            source.dismissError = null
            viewModel.dismissCorruptDatabase("db.corrupt-1")
            assertEquals(HomeUiState.Ready(emptySummary), viewModel.state.value)
            assertEquals(listOf("db.corrupt-1"), source.dismissals)
        }
}
