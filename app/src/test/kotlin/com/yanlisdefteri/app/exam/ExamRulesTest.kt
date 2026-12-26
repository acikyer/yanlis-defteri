package com.yanlisdefteri.app.exam

import com.yanlisdefteri.app.testing.TEST_NOW
import com.yanlisdefteri.app.testing.TestClock
import com.yanlisdefteri.app.testing.examQuestions
import com.yanlisdefteri.core.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ExamRulesTest {
    private val session = ExamSession("e", Subject.MATH, listOf(1, 2, 3, 4), TEST_NOW, 90)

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
    fun unlearnedQuestionsComeFirstAndLearnedOnesFillTheRest() {
        val candidates = examQuestions(10) { it > 6 }

        val few = pickQuestions(candidates, 5, Random(1))
        val all = pickQuestions(candidates, 8, Random(1))

        assertTrue(few.none { it.learned })
        assertEquals(5, few.map { it.questionId }.toSet().size)
        assertEquals((1L..6L).toSet(), all.take(6).map { it.questionId }.toSet())
        assertEquals(2, all.drop(6).count { it.learned })
        assertEquals(few, pickQuestions(candidates, 5, Random(1)))
        assertEquals(10, pickQuestions(candidates, 50, Random(1)).size)
    }

    @Test
    fun countdownKeepsMinutesAboveAnHour() {
        assertEquals("90:00", formatCountdown(5400))
        assertEquals("18:24", formatCountdown(1104))
        assertEquals("00:00", formatCountdown(0))
    }

    @Test
    fun remainingTimeStaysBetweenZeroAndTotal() {
        val clock = TestClock()
        assertEquals(5400, session.remainingSeconds(clock))
        clock.now += 1
        assertEquals(5400, session.remainingSeconds(clock))
        clock.advanceSeconds(5399)
        assertEquals(1, session.remainingSeconds(clock))
        clock.advanceSeconds(10_000)
        assertEquals(0, session.remainingSeconds(clock))
        clock.now = TEST_NOW - 3_600_000
        assertEquals(5400, session.remainingSeconds(clock))
    }

    @Test
    fun deletedQuestionsDropWhileCurrentQuestionStaysSelected() {
        val current = session.copy(position = 2, marks = mapOf(1L to true, 3L to false))

        val kept = current.keepOnly(setOf(2, 3, 4))

        assertEquals(listOf(2L, 3L, 4L), kept.questionIds)
        assertEquals(1, kept.position)
        assertEquals(mapOf(3L to false), kept.marks)
        assertEquals(1, session.copy(position = 3).keepOnly(setOf(1, 2)).position)
    }
}
