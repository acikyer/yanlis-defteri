package com.yanlisdefteri.app.ui

import com.yanlisdefteri.app.testing.MutableClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class DayFlowTest {
    @Test
    fun emitsOncePerDayAndTurnsAtMidnight() =
        runTest {
            val clock = MutableClock(Instant.parse("2026-12-31T23:59:30Z"))
            val days = mutableListOf<LocalDate>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { todayFlow(clock).toList(days) }

            clock.now = Instant.parse("2027-01-01T00:00:00Z")
            advanceTimeBy(29_999)
            assertEquals(listOf(LocalDate.of(2026, 12, 31)), days)
            advanceTimeBy(1)
            runCurrent()
            assertEquals(listOf(LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 1)), days)

            advanceTimeBy(180_000)
            assertEquals(2, days.size)
        }
}
