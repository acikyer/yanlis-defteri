package com.yanlisdefteri.app.ui.results

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLog
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class ResultsViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.results(gateway: ResultsGateway) =
        ResultsViewModel(gateway) { TODAY }.also { it.state.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler)) }

    private fun duplicateGateway() =
        FakeResultsGateway(ResultsSnapshot(listOf(draft("1", duplicateOf = "50"), draft("2", duplicateOf = "51")))).also {
            it.pairs.value = mapOf("1" to pair(topic = "Olasılık"), "2" to pair(topic = "Basınç"))
        }

    @Test
    fun stateFollowsGatewayAndHintComesFromFirstDuplicate() =
        runTest {
            val gateway = duplicateGateway()
            val viewModel = results(gateway)
            assertEquals(
                "Olasılık",
                viewModel.state.value.duplicateHint
                    ?.topicName,
            )

            gateway.keepBoth("1")

            assertEquals(
                "Basınç",
                viewModel.state.value.duplicateHint
                    ?.topicName,
            )
            assertNull(
                viewModel.state.value.snapshot.drafts
                    .first()
                    .duplicateOf,
            )
        }

    @Test
    fun observeFailureIsShownAndRetryRecovers() =
        runTest {
            val gateway = FakeResultsGateway(ResultsSnapshot(listOf(draft("1"))))
            gateway.observeFailure = IOException("disk")
            val viewModel = results(gateway)
            assertEquals(ResultsError.STORAGE, viewModel.state.value.loadError)

            gateway.observeFailure = null
            viewModel.retry()

            assertNull(viewModel.state.value.loadError)
            assertEquals(1, viewModel.state.value.snapshot.drafts.size)
        }

    @Test
    fun secondSaveWhileSavingDoesNothing() =
        runTest {
            val gateway = FakeResultsGateway(ResultsSnapshot(listOf(draft("1"))))
            gateway.gate = CompletableDeferred()
            val viewModel = results(gateway)

            viewModel.save(listOf("1"), false)
            viewModel.save(listOf("1"), false)
            assertTrue(viewModel.state.value.saving)
            gateway.gate?.complete(Unit)

            assertEquals(listOf("save [1]"), gateway.calls)
            assertTrue(viewModel.state.value.saved)
            viewModel.consumeSaved()
            assertFalse(viewModel.state.value.saved)
        }

    @Test
    fun failedSaveKeepsDraftsAndCanBeRetried() =
        runTest {
            val gateway = FakeResultsGateway(ResultsSnapshot(listOf(draft("1"))))
            gateway.failure = IllegalStateException("x")
            val viewModel = results(gateway)

            viewModel.save(listOf("1"), false)

            assertEquals(ResultsError.UNKNOWN, viewModel.state.value.actionError)
            assertFalse(viewModel.state.value.saving)
            assertFalse(viewModel.state.value.saved)
            assertEquals(1, viewModel.state.value.snapshot.drafts.size)

            gateway.failure = null
            viewModel.save(listOf("1"), false)

            assertNull(viewModel.state.value.actionError)
            assertTrue(viewModel.state.value.saved)
        }

    @Test
    fun son05KeepAnywayMovesPhotoToDraftsWithLowQuality() =
        runTest {
            val gateway = FakeResultsGateway(ResultsSnapshot(failed = listOf(failed("4"))))
            val viewModel = results(gateway)

            viewModel.keepAnyway("4")

            assertTrue(
                viewModel.state.value.snapshot.failed
                    .isEmpty(),
            )
            assertTrue(
                viewModel.state.value.snapshot.drafts
                    .single()
                    .lowQuality,
            )
            assertTrue(
                viewModel.state.value.busyPhotoIds
                    .isEmpty(),
            )
        }

    @Test
    fun rejectedPhotoActionShowsErrorAndFreesTheRow() =
        runTest {
            val gateway = FakeResultsGateway(ResultsSnapshot(failed = listOf(failed("4", reason = null))))
            gateway.failure = PhotoActionRejectedException()
            val viewModel = results(gateway)

            viewModel.retryPhoto("4")

            assertEquals(ResultsError.PHOTO, viewModel.state.value.actionError)
            assertTrue(
                viewModel.state.value.busyPhotoIds
                    .isEmpty(),
            )

            gateway.failure = null
            viewModel.discardPhoto("4")

            assertNull(viewModel.state.value.actionError)
            assertEquals(listOf("retryPhoto 4", "discardPhoto 4"), gateway.calls)
        }

    @Test
    fun decisionIsNotRepeatedAndOwnRemovalDoesNotCloseBeforeNextPair() =
        runTest {
            val gateway = duplicateGateway()
            gateway.gate = CompletableDeferred()
            val viewModel = DuplicateViewModel(gateway, SavedStateHandle(), "1") { TODAY }

            viewModel.discardNew("1")
            viewModel.keepBoth("1")
            gateway.pairs.value = gateway.pairs.value - "1"
            assertFalse(viewModel.state.value.closed)
            gateway.gate?.complete(Unit)

            assertEquals(listOf("discard 1"), gateway.calls)
            assertEquals(
                "Basınç",
                viewModel.state.value.pair
                    ?.topicName,
            )
            assertFalse(viewModel.state.value.deciding)
        }

    @Test
    fun failedDecisionKeepsPairAndShowsError() =
        runTest {
            val gateway = duplicateGateway()
            gateway.failure = IOException("disk")
            val viewModel = DuplicateViewModel(gateway, SavedStateHandle(), "1") { TODAY }

            viewModel.keepBoth("1")

            assertEquals(ResultsError.STORAGE, viewModel.state.value.actionError)
            assertEquals(
                "Olasılık",
                viewModel.state.value.pair
                    ?.topicName,
            )
            assertFalse(viewModel.state.value.closed)
        }

    @Test
    fun restoredViewModelContinuesFromCurrentPair() =
        runTest {
            val gateway = duplicateGateway()
            val saved = SavedStateHandle()
            DuplicateViewModel(gateway, saved, "1") { TODAY }.keepBoth("1")

            val restored = DuplicateViewModel(gateway, saved, "1") { TODAY }

            assertEquals(
                "Basınç",
                restored.state.value.pair
                    ?.topicName,
            )
        }

    @Test
    fun secondTapNeverDecidesTheUnseenPair() =
        runTest {
            val gateway = duplicateGateway()
            val viewModel = DuplicateViewModel(gateway, SavedStateHandle(), "1") { TODAY }

            viewModel.discardNew("1")
            viewModel.discardNew("1")
            viewModel.discardNew("2")
            viewModel.keepBoth("2")

            assertEquals(listOf("discard 1"), gateway.calls)
            assertTrue(viewModel.state.value.locked)

            advanceTimeBy(501)
            assertFalse(viewModel.state.value.locked)
            viewModel.keepBoth("1")
            viewModel.keepBoth("2")

            assertEquals(listOf("discard 1", "keepBoth 2"), gateway.calls)
        }

    @Test
    fun pairWithDeletedTwinIsSkippedToTheNextOne() =
        runTest {
            val gateway = duplicateGateway()
            gateway.pairs.value = gateway.pairs.value - "1"

            val viewModel = DuplicateViewModel(gateway, SavedStateHandle(), "1") { TODAY }

            assertFalse(viewModel.state.value.closed)
            assertEquals("2", viewModel.state.value.questionId)
            assertEquals(
                "Basınç",
                viewModel.state.value.pair
                    ?.topicName,
            )
        }

    @Test
    fun resubscribingAfterTheTimeoutNeverGoesBackToLoading() =
        runTest {
            val viewModel = ResultsViewModel(FakeResultsGateway(ResultsSnapshot(listOf(draft("1"))))) { TODAY }
            val dispatcher = UnconfinedTestDispatcher(testScheduler)
            val first = viewModel.state.launchIn(backgroundScope + dispatcher)
            first.cancel()
            advanceTimeBy(11_000)

            val seen = mutableListOf<ResultsUiState>()
            backgroundScope.launch(dispatcher) { viewModel.state.toList(seen) }
            advanceTimeBy(1)

            assertTrue(seen.all { !it.loading && it.snapshot.drafts.size == 1 })
        }

    @Test
    fun savedDraftsStayUncountedWhileTheListLags() =
        runTest {
            val gateway = FakeResultsGateway(ResultsSnapshot(listOf(draft("1"), draft("2"))))
            gateway.delaySavedList = true
            val viewModel = results(gateway)

            viewModel.save(listOf("1", "2"), false)
            viewModel.consumeSaved()
            viewModel.save(listOf("1", "2"), false)

            assertTrue(
                viewModel.state.value.snapshot.drafts
                    .isEmpty(),
            )
            assertFalse(viewModel.state.value.saved)
            assertEquals(listOf("save [1, 2]"), gateway.calls)
        }

    @Test
    fun failedHintIsLoggedWithoutItsMessage() =
        runTest {
            val gateway = duplicateGateway()
            gateway.duplicateFailure = IllegalStateException("/foto/gizli.jpg")

            val viewModel = results(gateway)

            assertNull(viewModel.state.value.duplicateHint)
            val entry = ShadowLog.getLogsForTag("Results").first()
            assertTrue(entry.msg.contains("IllegalStateException"))
            assertFalse(entry.msg.contains("gizli"))
            assertNull(entry.throwable)
        }
}
