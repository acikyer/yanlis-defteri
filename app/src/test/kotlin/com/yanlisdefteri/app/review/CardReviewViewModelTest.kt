package com.yanlisdefteri.app.review

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class CardReviewViewModelTest {
    private val handle = SavedStateHandle()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun model(
        gateway: FakeReviewGateway,
        state: SavedStateHandle = handle,
    ) = CardReviewViewModel(state, gateway, FakeSettingsGateway()) { TEST_DAY }

    private fun cards(count: Int) = (1..count).map { reviewCard("$it") }

    // Süreç ölümünde ViewModel gider, yalnız saklanan değerler yeni tutamağa geçer.
    private fun SavedStateHandle.copy() = SavedStateHandle(keys().associateWith { get<Any>(it) })

    private fun CardReviewViewModel.card() = state.value as ReviewUiState.Card

    @Test
    fun sessionTakesRemainingGoal() {
        assertEquals(6, model(FakeReviewGateway(cards(15), doneToday = 4), SavedStateHandle()).card().total)
        assertEquals(3, model(FakeReviewGateway(cards(3)), SavedStateHandle()).card().total)
    }

    @Test
    fun finishedGoalStartsAnotherFullSession() {
        assertEquals(10, model(FakeReviewGateway(cards(15), doneToday = 12)).card().total)
    }

    @Test
    fun processDeathResumesAtSameCardAndFace() {
        val gateway = FakeReviewGateway(listOf(reviewCard("1"), reviewCard("2", withSolution = true), reviewCard("3")))
        val first = model(gateway)
        first.mark("1", true)
        first.turn(true)

        val restored = model(gateway, handle.copy()).card()

        assertEquals("2", restored.card.questionId)
        assertEquals(2, restored.position)
        assertEquals(3, restored.total)
        assertTrue(restored.showBack)
    }

    @Test
    fun resultWrittenAfterStateWasSavedIsNotWrittenAgain() {
        val gateway = FakeReviewGateway(cards(3))
        val first = model(gateway)
        val beforeMark = handle.copy()
        first.mark("1", false)

        val restored = model(gateway, beforeMark)

        assertEquals("2", restored.card().card.questionId)
        restored.mark("2", true)
        restored.mark("3", true)
        assertEquals(ReviewUiState.Done(false, 2, 1, false), restored.state.value)
        assertEquals(listOf("1", "2", "3"), gateway.records.map { it.first })
    }

    @Test
    fun deletedQuestionsDropOutAfterRestore() {
        val gateway = FakeReviewGateway(cards(4))
        model(gateway).mark("1", true)
        gateway.stored.remove("1")
        gateway.stored.remove("3")

        val restored = model(gateway, handle.copy()).card()

        assertEquals("2", restored.card.questionId)
        assertEquals(1, restored.position)
        assertEquals(2, restored.total)
    }

    @Test
    fun allDeletedStartsFreshSession() {
        val gateway = FakeReviewGateway(cards(2))
        model(gateway)
        gateway.stored.clear()

        assertEquals(ReviewUiState.Empty, model(gateway, handle.copy()).state.value)
    }

    @Test
    fun staleMarkForPreviousCardIsIgnored() {
        val gateway = FakeReviewGateway(cards(3))
        val viewModel = model(gateway)

        viewModel.mark("1", true)
        viewModel.mark("1", true)

        assertEquals(listOf("1" to true), gateway.records)
        assertEquals(2, viewModel.card().position)
    }

    @Test
    fun questionDeletedWhileOpenIsSkippedWithoutError() {
        val gateway = FakeReviewGateway(cards(3))
        val viewModel = model(gateway)
        gateway.stored.remove("1")

        viewModel.mark("1", true)

        assertEquals("2", viewModel.card().card.questionId)
        viewModel.mark("2", true)
        viewModel.mark("3", false)
        assertEquals(ReviewUiState.Done(false, 1, 1, false), viewModel.state.value)
    }

    @Test
    fun solutionCannotOpenWithoutPhoto() {
        val viewModel = model(FakeReviewGateway(cards(1)))

        viewModel.turn(true)

        assertEquals(false, viewModel.card().showBack)
    }

    private var day = TEST_DAY

    private fun dated(
        gateway: FakeReviewGateway,
        state: SavedStateHandle = handle,
    ) = CardReviewViewModel(state, gateway, FakeSettingsGateway()) { day }

    @Test
    fun resumeOnANewDayKeepsHalfSessionAndRefreshesDate() {
        val gateway = FakeReviewGateway(cards(3))
        val viewModel = dated(gateway)
        viewModel.mark("1", true)
        day = TEST_DAY.plusDays(1)

        viewModel.onResume()

        assertEquals(day, viewModel.card().today)
        assertEquals(2, viewModel.card().position)
        assertEquals(3, viewModel.card().total)
    }

    @Test
    fun resumeOnANewDayReplacesSummary() {
        val gateway = FakeReviewGateway(cards(1))
        val viewModel = dated(gateway)
        viewModel.mark("1", true)
        viewModel.onResume()
        assertTrue(viewModel.state.value is ReviewUiState.Done)
        day = TEST_DAY.plusDays(1)
        gateway.due += "1"

        viewModel.onResume()

        assertEquals(1, viewModel.card().position)
    }

    @Test
    fun yesterdaysSummaryIsNotRestoredAfterProcessDeath() {
        val gateway = FakeReviewGateway(cards(1))
        dated(gateway).mark("1", true)
        assertTrue(dated(gateway, handle.copy()).state.value is ReviewUiState.Done)
        day = TEST_DAY.plusDays(1)

        assertEquals(ReviewUiState.Empty, dated(gateway, handle.copy()).state.value)
    }

    @Test
    fun deletedOpenCardDoesNotPassItsBackFaceOn() {
        val gateway = FakeReviewGateway((1..2).map { reviewCard("$it", withSolution = true) })
        model(gateway).turn(true)
        gateway.stored.remove("1")

        assertEquals(false, model(gateway, handle.copy()).card().showBack)
    }
}
