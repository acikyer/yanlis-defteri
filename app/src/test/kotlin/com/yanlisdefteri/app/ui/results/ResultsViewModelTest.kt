package com.yanlisdefteri.app.ui.results

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class ResultsViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.results(gateway: ResultsGateway) =
        ResultsViewModel(gateway) { TODAY }.also { it.state.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler)) }

    private fun duplicateGateway() =
        FakeResultsGateway(ResultsSnapshot(listOf(draft(1, duplicateOf = 50), draft(2, duplicateOf = 51)))).also {
            it.pairs.value = mapOf(1L to pair(topic = "Olasılık"), 2L to pair(topic = "Basınç"))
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

            gateway.keepBoth(1)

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
            val gateway = FakeResultsGateway(ResultsSnapshot(listOf(draft(1))))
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
            val gateway = FakeResultsGateway(ResultsSnapshot(listOf(draft(1))))
            gateway.gate = CompletableDeferred()
            val viewModel = results(gateway)

            viewModel.save(listOf(1))
            viewModel.save(listOf(1))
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
            val gateway = FakeResultsGateway(ResultsSnapshot(listOf(draft(1))))
            gateway.failure = IllegalStateException("x")
            val viewModel = results(gateway)

            viewModel.save(listOf(1))

            assertEquals(ResultsError.UNKNOWN, viewModel.state.value.actionError)
            assertFalse(viewModel.state.value.saving)
            assertFalse(viewModel.state.value.saved)
            assertEquals(1, viewModel.state.value.snapshot.drafts.size)

            gateway.failure = null
            viewModel.save(listOf(1))

            assertNull(viewModel.state.value.actionError)
            assertTrue(viewModel.state.value.saved)
        }

    @Test
    fun son05KeepAnywayMovesPhotoToDraftsWithLowQuality() =
        runTest {
            val gateway = FakeResultsGateway(ResultsSnapshot(failed = listOf(failed(4))))
            val viewModel = results(gateway)

            viewModel.keepAnyway(4)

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
    fun decisionIsNotRepeatedAndOwnRemovalDoesNotCloseBeforeNextPair() =
        runTest {
            val gateway = duplicateGateway()
            gateway.gate = CompletableDeferred()
            val viewModel = DuplicateViewModel(gateway, SavedStateHandle(), 1) { TODAY }

            viewModel.discardNew()
            viewModel.keepBoth()
            gateway.pairs.value = gateway.pairs.value - 1L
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
            val viewModel = DuplicateViewModel(gateway, SavedStateHandle(), 1) { TODAY }

            viewModel.keepBoth()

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
            DuplicateViewModel(gateway, saved, 1) { TODAY }.keepBoth()

            val restored = DuplicateViewModel(gateway, saved, 1) { TODAY }

            assertEquals(
                "Basınç",
                restored.state.value.pair
                    ?.topicName,
            )
        }
}
