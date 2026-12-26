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
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class ReviewSettingsViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun unsavedDraftSurvivesProcessDeath() {
        val gateway = FakeSettingsGateway()
        val handle = SavedStateHandle()
        val first = ReviewSettingsViewModel(handle, gateway) {}
        first.setGoal(7)
        first.setReminderEnabled(false)
        first.setReminderTime(LocalTime.of(21, 5))

        val restored = ReviewSettingsViewModel(SavedStateHandle(handle.keys().associateWith { handle.get<Any>(it) }), gateway) {}

        val draft = (restored.state.value as ReviewSettingsState.Editing).draft
        assertEquals(ReviewSettings(7, false, LocalTime.of(21, 5)), draft)
        assertEquals(emptyList<ReviewSettings>(), gateway.saves)
    }
}
