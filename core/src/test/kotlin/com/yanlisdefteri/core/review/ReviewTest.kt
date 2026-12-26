package com.yanlisdefteri.core.review

import com.yanlisdefteri.core.day
import com.yanlisdefteri.core.entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewTest {
    private val start = day("2026-12-01")

    @Test
    fun firstReviewIsTomorrow() {
        val state = ReviewSchedule.initial(start)
        assertEquals(start.plusDays(1), state.nextDue)
        assertFalse(state.isDue(start))
        assertTrue(state.isDue(start.plusDays(1)))
        assertTrue(state.isDue(start.plusDays(9)))
    }

    @Test
    fun solvingClimbsTheIntervalsThenStops() {
        var state = ReviewSchedule.initial(start)
        val gaps = mutableListOf<Long>()
        val learned = mutableListOf<Boolean>()
        var today = start.plusDays(1)
        repeat(4) {
            state = ReviewSchedule.answer(state, solved = true, on = today)
            val next = requireNotNull(state.nextDue)
            gaps.add(next.toEpochDay() - today.toEpochDay())
            learned.add(state.learned)
            today = next
        }
        assertEquals(listOf(3L, 7L, 14L, 30L), gaps)
        assertEquals(listOf(false, false, true, true), learned)
        state = ReviewSchedule.answer(state, solved = true, on = today)
        assertNull(state.nextDue)
        assertTrue(state.learned)
        assertFalse(state.isDue(today.plusDays(400)))
    }

    @Test
    fun failingResetsToOneDayAndForgets() {
        val learned = ReviewState(3, start)
        val state = ReviewSchedule.answer(learned, solved = false, on = start)
        assertEquals(ReviewState(0, start.plusDays(1)), state)
        assertFalse(state.learned)
    }

    @Test
    fun finishedQuestionStaysFinishedWhenSolvedAgain() {
        val done = ReviewState(5, null)
        assertEquals(done.copy(lastSolvedOn = start), ReviewSchedule.answer(done, solved = true, on = start))
        assertEquals(start.plusDays(1), ReviewSchedule.answer(done, solved = false, on = start).nextDue)
    }

    @Test
    fun repeatedSolvingOnOneDayCountsOnce() {
        val today = start.plusDays(1)
        val once = ReviewSchedule.answer(ReviewSchedule.initial(start), solved = true, on = today)
        var again = once
        repeat(3) { again = ReviewSchedule.answer(again, solved = true, on = today) }
        assertEquals(ReviewState(1, today.plusDays(3), today), again)
        assertFalse(again.learned)
        val failed = ReviewSchedule.answer(again, solved = false, on = today)
        assertEquals(ReviewState(0, today.plusDays(1), today), failed)
        assertEquals(failed, ReviewSchedule.answer(failed, solved = true, on = today))
        val tomorrow = ReviewSchedule.answer(failed, solved = true, on = today.plusDays(1))
        assertEquals(1, tomorrow.streak)
    }

    @Test
    fun dailyGoalIsBoundedByPendingAndDone() {
        assertEquals(5, DailyGoal.remainingToday(pending = 20, goal = 5, doneToday = 0))
        assertEquals(2, DailyGoal.remainingToday(pending = 2, goal = 5, doneToday = 0))
        assertEquals(1, DailyGoal.remainingToday(pending = 20, goal = 5, doneToday = 4))
        assertEquals(0, DailyGoal.remainingToday(pending = 20, goal = 5, doneToday = 9))
        assertEquals(0, DailyGoal.remainingToday(pending = 0, goal = 5, doneToday = 0))
        assertEquals(0, DailyGoal.remainingToday(pending = 3, goal = 0, doneToday = 0))
    }

    @Test
    fun warnsAboutTheMostRepeatedTopicOfThisMonth() {
        val entries =
            (1..3).map { entry("a$it", "2026-12-0$it", topic = "a") } +
                (1..5).map { entry("b$it", "2026-12-1$it", topic = "b") } +
                (1..9).map { entry("old$it", "2026-11-0$it", topic = "old") }
        assertEquals(RepeatWarning("b", 5), RepeatedMistake.warning(entries, day("2026-12-26")))
    }

    @Test
    fun noWarningBelowThresholdOrWithoutTopic() {
        val two = (1..2).map { entry("a$it", topic = "a") } + (1..4).map { entry("n$it", topic = null) }
        assertNull(RepeatedMistake.warning(two, day("2026-12-26")))
        assertNull(RepeatedMistake.warning(emptyList(), day("2026-12-26")))
        val lastYear = (1..3).map { entry("y$it", "2025-12-0$it") }
        assertNull(RepeatedMistake.warning(lastYear, day("2026-12-26")))
    }

    @Test
    fun tieGoesToTheMostRecentTopic() {
        val entries =
            (1..3).map { entry("a$it", "2026-12-0$it", topic = "a") } +
                (1..3).map { entry("b$it", "2026-12-1$it", topic = "b") }
        assertEquals("b", RepeatedMistake.warning(entries, day("2026-12-26"))?.topicId)
    }

    @Test
    fun topicStatusCountsOnlyOpenEntries() {
        assertEquals(TopicSummary(TopicStatus.NONE, 0), TopicStatuses.of(emptyList()))
        assertEquals(TopicSummary(TopicStatus.LEARNED, 0), TopicStatuses.of(listOf(entry("1", learned = true))))
        assertEquals(TopicSummary(TopicStatus.OPEN_FEW, 1), TopicStatuses.of(listOf(entry("1"))))
        val two = listOf(entry("1"), entry("2"), entry("3", learned = true))
        assertEquals(TopicSummary(TopicStatus.OPEN_FEW, 2), TopicStatuses.of(two))
        assertEquals(TopicSummary(TopicStatus.OPEN_MANY, 3), TopicStatuses.of((1..3).map { entry("$it") }))
        val map = TopicStatuses.byTopic(listOf(entry("1", topic = "a"), entry("2", topic = null)))
        assertEquals(setOf("a"), map.keys)
    }
}
