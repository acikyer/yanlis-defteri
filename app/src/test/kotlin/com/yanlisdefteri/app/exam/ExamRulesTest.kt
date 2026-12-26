package com.yanlisdefteri.app.exam

import com.yanlisdefteri.app.testing.MutableClock
import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.data.db.ExamEntity
import com.yanlisdefteri.data.db.ExamState
import org.junit.Assert.assertEquals
import org.junit.Test

class ExamRulesTest {
    @Test
    fun defaultsFollowAvailableCount() {
        assertEquals(0, defaultQuestionCount(0))
        assertEquals(7, defaultQuestionCount(7))
        assertEquals(10, defaultQuestionCount(21))
        assertEquals(0, defaultMinutes(0))
        assertEquals(21, defaultMinutes(7))
        assertEquals(180, defaultMinutes(70))
    }

    @Test
    fun countdownKeepsMinutesAboveAnHour() {
        assertEquals("90:00", formatCountdown(5400))
        assertEquals("18:24", formatCountdown(1104))
        assertEquals("00:00", formatCountdown(0))
    }

    @Test
    fun remainingTimeStaysBetweenZeroAndTotal() {
        val clock = MutableClock()
        val start = clock.now
        val exam =
            ExamEntity("e", Subject.MATH, 1, 5400, start.toEpochMilli(), start.toEpochMilli() + 5_400_000, ExamState.RUNNING)

        assertEquals(5400, remainingSeconds(exam, clock))
        clock.now = start.plusMillis(1)
        assertEquals(5400, remainingSeconds(exam, clock))
        clock.now = start.plusSeconds(5399).plusMillis(1)
        assertEquals(1, remainingSeconds(exam, clock))
        clock.now = start.plusSeconds(20_000)
        assertEquals(0, remainingSeconds(exam, clock))
        clock.now = start.minusSeconds(3600)
        assertEquals(5400, remainingSeconds(exam, clock))
    }
}
