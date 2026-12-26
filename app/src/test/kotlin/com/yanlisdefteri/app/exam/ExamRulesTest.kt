package com.yanlisdefteri.app.exam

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
    fun remainingSecondsAreRoundedUp() {
        assertEquals(0, secondsRoundedUp(0))
        assertEquals(1, secondsRoundedUp(1))
        assertEquals(1, secondsRoundedUp(1000))
        assertEquals(5400, secondsRoundedUp(5_399_001))
    }
}
